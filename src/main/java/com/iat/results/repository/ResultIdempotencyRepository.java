package com.iat.results.repository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.iat.results.entity.ResultIdempotency;

@Repository
public class ResultIdempotencyRepository extends JpaRepository<ResultIdempotency.Key, ResultIdempotency> {

	@Transactional(readOnly = true)
	public boolean keyExists(String idempotencyKey, Long clientId) {
		return get(new ResultIdempotency.Key(idempotencyKey, clientId)) != null;
	}

	@Transactional
	public void saveKey(String idempotencyKey, Long clientId, Long resultId) {
		add(new ResultIdempotency(idempotencyKey, clientId, resultId));
	}
}
