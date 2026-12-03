package com.iat.results.repository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.criteria.CriteriaDelete;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Root;
import com.iat.results.entity.ResultIdempotency;

@Repository
public class ResultIdempotencyRepository extends JpaRepository<ResultIdempotency.Key, ResultIdempotency> {

	@Transactional(readOnly = true)
	public boolean keyExists(String idempotencyKey, Long clientId) {
		return get(new ResultIdempotency.Key(idempotencyKey, clientId)) != null;
	}

	@Scheduled(fixedDelay = 3_600_000L, initialDelay = 0L)
	@Transactional
	public void cleanUp() {
		CriteriaBuilder cb = entityManager.getCriteriaBuilder();
		CriteriaDelete<ResultIdempotency> delete = cb.createCriteriaDelete(ResultIdempotency.class);
		Root<ResultIdempotency> root = delete.from(ResultIdempotency.class);
		delete.where(cb.lessThan(root.get("created_at"), Instant.now().minus(1, ChronoUnit.HOURS)));
		entityManager.createQuery(delete).executeUpdate();
	}
}
