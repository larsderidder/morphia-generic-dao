# Morphia Generic DAO

Generic DAO base class for Morphia ORM providing type-safe CRUD operations with composition over inheritance.

## Features

- **Generic CRUD operations** - create, read, update, delete
- **Composition pattern** - wraps Morphia's BasicDAO cleanly
- **Field-based queries** - find by any field without writing queries
- **Validation hooks** - override to add custom validation
- **Optional support** - modern Java Optional API
- **Count and exists** - convenience methods for common operations
- **Type-safe** - compile-time type checking with generics

## Installation

### Maven

```xml
<dependency>
    <groupId>com.github.larsderidder</groupId>
    <artifactId>morphia-generic-dao</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Usage

### Define Your Entity

```java
@Entity
public class User {
    @Id
    private ObjectId id;

    private String username;
    private String email;

    // constructors, getters, setters
}
```

### Create a DAO

```java
public class UserDAO extends GenericDAO<User> {

    public UserDAO(Datastore datastore) {
        super(User.class, datastore);
    }

    // Add custom validation
    @Override
    protected void validateBeforeCreate(User user) throws DAOException {
        if (user.getUsername() == null || user.getUsername().isEmpty()) {
            throw new DAOException("Username is required");
        }

        if (exists("username", user.getUsername())) {
            throw new DAOException("Username already exists");
        }
    }

    // Add custom query methods
    public User findByUsername(String username) {
        return findByField("username", username);
    }
}
```

### Basic CRUD Operations

```java
// Create
User user = new User("john", "john@example.com");
User saved = userDAO.create(user);

// Read
User found = userDAO.findById(saved.getId());
User byUsername = userDAO.findByField("username", "john");
List<User> all = userDAO.findAll();

// Update
user.setEmail("newemail@example.com");
userDAO.update(user);

// Delete
userDAO.deleteById(user.getId());
userDAO.deleteByField("username", "john");
```

### Query by Multiple Fields

```java
Map<String, Object> criteria = new HashMap<>();
criteria.put("status", "active");
criteria.put("role", "admin");

List<User> activeAdmins = userDAO.findByMultipleFields(criteria);
```

### Check Existence

```java
if (userDAO.exists("email", "john@example.com")) {
    System.out.println("Email already registered");
}

long userCount = userDAO.count();
long activeCount = userDAO.countByField("status", "active");
```

### Advanced Queries

```java
public class UserDAO extends GenericDAO<User> {

    public List<User> findByAgeRange(int minAge, int maxAge) {
        return createQuery()
            .field("age").greaterThanOrEq(minAge)
            .field("age").lessThanOrEq(maxAge)
            .asList();
    }
}
```

### With Optional

```java
Optional<User> maybeUser = userDAO.findByIdOptional(userId);

maybeUser.ifPresent(user -> {
    System.out.println("Found: " + user.getUsername());
});

User user = maybeUser.orElseThrow(() ->
    new RuntimeException("User not found")
);
```

## Design Pattern

This library uses **composition over inheritance**:

```
GenericDAO<T>
    └─ wraps BasicDAO<T, ObjectId>
         └─ Morphia internals
```

Benefits:
- Clean separation of concerns
- Easy to test and mock
- No leaky abstractions
- Simple to extend

## Requirements

- Java 8+
- Morphia 1.3+
- MongoDB 3.0+
- SLF4J for logging

## License

MIT License - see [LICENSE](LICENSE) file.
