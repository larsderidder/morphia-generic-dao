package com.github.larsderidder.morphia;

import org.bson.types.ObjectId;
import org.mongodb.morphia.Datastore;
import org.mongodb.morphia.Key;
import org.mongodb.morphia.dao.BasicDAO;
import org.mongodb.morphia.query.Query;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Generic DAO base class for Morphia ORM operations.
 * Uses composition over inheritance for clean abstraction of MongoDB internals.
 *
 * @param <T> the entity type
 */
public abstract class GenericDAO<T> {

    private static final Logger LOG = LoggerFactory.getLogger(GenericDAO.class);

    private final BasicDAO<T, ObjectId> basicDAO;
    private final Class<T> entityClass;

    /**
     * Creates a DAO for the given entity type.
     *
     * @param entityClass the entity class
     * @param datastore the Morphia datastore
     */
    protected GenericDAO(Class<T> entityClass, Datastore datastore) {
        this.entityClass = entityClass;
        this.basicDAO = new BasicDAO<>(entityClass, datastore);
        LOG.info("GenericDAO created for entity: {}", entityClass.getSimpleName());
    }

    /**
     * Gets the Morphia datastore for advanced queries.
     *
     * @return the datastore
     */
    protected Datastore getDatastore() {
        return basicDAO.getDatastore();
    }

    /**
     * Gets the entity class.
     *
     * @return the entity class
     */
    protected Class<T> getEntityClass() {
        return entityClass;
    }

    /**
     * Counts all entities of this type.
     *
     * @return the count
     */
    public long count() {
        return basicDAO.count();
    }

    /**
     * Counts entities matching a field value.
     *
     * @param fieldName the field name
     * @param value the field value
     * @return the count of matching entities
     */
    public long countByField(String fieldName, Object value) {
        return createQueryForField(fieldName, value).count();
    }

    /**
     * Creates and persists a new entity with validation.
     *
     * @param entity the entity to create
     * @return the persisted entity with generated ID
     * @throws DAOException if validation fails or entity already exists
     */
    public T create(T entity) throws DAOException {
        validateBeforeCreate(entity);
        return persistAndRetrieve(entity);
    }

    /**
     * Checks if an entity exists with the given field value.
     *
     * @param fieldName the field name
     * @param value the field value
     * @return true if exists, false otherwise
     */
    public boolean exists(String fieldName, Object value) {
        return findByField(fieldName, value) != null;
    }

    /**
     * Finds all entities of this type.
     *
     * @return list of all entities
     */
    public List<T> findAll() {
        return basicDAO.find().asList();
    }

    /**
     * Finds multiple entities by field value.
     *
     * @param fieldName the field name
     * @param value the field value
     * @return list of matching entities
     */
    public List<T> findAllByField(String fieldName, Object value) {
        return getDatastore().find(entityClass, fieldName, value).asList();
    }

    /**
     * Finds a single entity by field value.
     *
     * @param fieldName the field name
     * @param value the field value
     * @return the matching entity, or null if not found
     */
    public T findByField(String fieldName, Object value) {
        return createQueryForField(fieldName, value).get();
    }

    /**
     * Finds an entity by ObjectId.
     *
     * @param id the entity ID
     * @return the entity, or null if not found
     */
    public T findById(ObjectId id) {
        return basicDAO.get(id);
    }

    /**
     * Finds an entity by ObjectId, wrapped in Optional.
     *
     * @param id the entity ID
     * @return Optional containing the entity, or empty if not found
     */
    public Optional<T> findByIdOptional(ObjectId id) {
        return Optional.ofNullable(findById(id));
    }


    /**
     * Finds entities matching multiple field criteria.
     *
     * @param criteria map of field names to values
     * @return list of matching entities
     */
    public List<T> findByMultipleFields(Map<String, Object> criteria) {
        Query<T> query = getDatastore().createQuery(entityClass);

        for (Map.Entry<String, Object> entry : criteria.entrySet()) {
            query.field(entry.getKey()).equal(entry.getValue());
        }

        return query.asList();
    }


    /**
     * Updates an existing entity.
     * Finds the entity by a unique field, preserves the ObjectId, and merges.
     *
     * @param entity the entity with updated values
     * @param uniqueField the field name that uniquely identifies the entity
     * @param uniqueValue the value of the unique field
     * @throws DAOException if entity not found
     */
    public void update(T entity, String uniqueField, Object uniqueValue) throws DAOException {
        T existing = findByField(uniqueField, uniqueValue);

        if (existing == null) {
            throw new DAOException("Entity not found for update: " + uniqueField + "=" + uniqueValue);
        }

        // Preserve the ObjectId from existing entity
        try {
            java.lang.reflect.Field idField = findIdField(entity.getClass());
            idField.setAccessible(true);
            ObjectId existingId = (ObjectId) idField.get(existing);
            idField.set(entity, existingId);
        } catch (Exception e) {
            LOG.warn("Could not preserve ObjectId, using default merge behavior", e);
        }

        getDatastore().merge(entity);
    }

    /**
     * Updates an entity by its ObjectId.
     *
     * @param entity the entity with updated values
     */
    public void update(T entity) {
        getDatastore().merge(entity);
    }

    /**
     * Deletes an entity by its ObjectId.
     *
     * @param id the entity ID
     * @return the deleted entity, or null if not found
     */
    public T deleteById(ObjectId id) {
        Query<T> query = getDatastore().createQuery(entityClass)
                .field("_id").equal(id);
        return getDatastore().findAndDelete(query);
    }

    /**
     * Deletes a single entity by field value.
     *
     * @param fieldName the field name
     * @param value the field value
     * @return the deleted entity, or null if not found
     */
    public T deleteByField(String fieldName, Object value) {
        Query<T> query = getDatastore().createQuery(entityClass)
                .field(fieldName).equal(value);
        return getDatastore().findAndDelete(query);
    }

    /**
     * Deletes all entities matching a field value.
     *
     * @param fieldName the field name
     * @param value the field value
     * @return number of entities deleted
     */
    public int deleteAllByField(String fieldName, Object value) {
        List<T> entities = findAllByField(fieldName, value);

        for (T entity : entities) {
            getDatastore().delete(entity);
        }

        return entities.size();
    }

    /**
     * Deletes all entities of this type. Use with caution!
     *
     * @return number of entities deleted
     */
    public long deleteAll() {
        Query<T> query = getDatastore().createQuery(entityClass);
        return getDatastore().delete(query).getN();
    }

    /**
     * Validates entity before creation. Override to add custom validation logic.
     *
     * @param entity the entity to validate
     * @throws DAOException if validation fails
     */
    protected void validateBeforeCreate(T entity) throws DAOException {
        // Default: no validation - subclasses can override
    }

    /**
     * Creates a new query for advanced operations.
     *
     * @return a new Morphia Query
     */
    protected Query<T> createQuery() {
        return getDatastore().createQuery(entityClass);
    }

    private Query<T> createQueryForField(String fieldName, Object value) {
        return getDatastore().createQuery(entityClass)
                .field(fieldName)
                .equal(value);
    }

    private java.lang.reflect.Field findIdField(Class<?> clazz) throws NoSuchFieldException {
        // Try common ID field names
        for (String fieldName : new String[]{"id", "_id", "objectId"}) {
            try {
                return clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                // Continue searching
            }
        }

        // Search for @Id annotated field
        for (java.lang.reflect.Field field : clazz.getDeclaredFields()) {
            if (field.isAnnotationPresent(org.mongodb.morphia.annotations.Id.class)) {
                return field;
            }
        }

        throw new NoSuchFieldException("Could not find ID field in class: " + clazz.getName());
    }

    private T persistAndRetrieve(T entity) {
        Key<T> key = getDatastore().save(entity);
        return basicDAO.get((ObjectId) key.getId());
    }
}
