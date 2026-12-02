package com.iat.results.repository;

import java.io.Serializable;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Transactional
public abstract class JpaRepository<I extends Serializable, E extends Serializable> {

	@PersistenceContext
	protected EntityManager entityManager;

	protected final Class<I> idClass;

	protected final Class<E> entityClass;

	@SuppressWarnings("unchecked")
	protected JpaRepository() {
		Class<?> type = getClass();
		while (type != null && type != JpaRepository.class) {
			Type genericSuperclass = type.getGenericSuperclass();
			if (genericSuperclass instanceof ParameterizedType parameterizedType
					&& parameterizedType.getRawType() == JpaRepository.class) {
				this.idClass = (Class<I>) toClass(parameterizedType.getActualTypeArguments()[0]);
				this.entityClass = (Class<E>) toClass(parameterizedType.getActualTypeArguments()[1]);
				return;
			}
			type = type.getSuperclass();
		}
		throw new IllegalStateException("Could not resolve id and entity types for " + getClass().getName());
	}

	public EntityManager getEntityManager() {
		return entityManager;
	}

	@Transactional(readOnly = true)
	public E get(I id) {
		return entityManager.find(entityClass, id);
	}

	public void add(E entity) {
		entityManager.persist(entity);
	}

	public E update(E entity) {
		return merge(entity);
	}

	public E merge(E entity) {
		return entityManager.merge(entity);
	}

	public void delete(E entity) {
		entityManager.remove(entityManager.contains(entity) ? entity : entityManager.merge(entity));
	}

	public void deleteById(I id) {
		E entity = get(id);
		if (entity != null) {
			delete(entity);
		}
	}

	private static Class<?> toClass(Type type) {
		if (type instanceof Class<?> clazz) {
			return clazz;
		}
		if (type instanceof ParameterizedType parameterizedType && parameterizedType.getRawType() instanceof Class<?> clazz) {
			return clazz;
		}
		throw new IllegalStateException("Type argument is not a concrete class: " + type);
	}

}
