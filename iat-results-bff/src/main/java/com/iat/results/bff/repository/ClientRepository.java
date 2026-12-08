package com.iat.results.bff.repository;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.iat.results.bff.entity.Client;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
public class ClientRepository {

	@PersistenceContext
	private EntityManager entityManager;

	public Optional<Client> findActiveByProductKeyAndEmail(String productKey, String email) {
		List<Client> matches = entityManager.createQuery("""
				select c from Client c
				where c.productKey = :productKey
				and lower(c.email) = :email
				and c.frozen = false
				and c.deleted = false
				""", Client.class)
				.setParameter("productKey", productKey)
				.setParameter("email", email.toLowerCase(Locale.ROOT))
				.setMaxResults(1)
				.getResultList();
		return matches.stream().findFirst();
	}

	@Transactional
	public Client save(Client client) {
		entityManager.persist(client);
		entityManager.flush();
		return client;
	}

}
