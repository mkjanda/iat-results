package com.iat.results.repository;


import java.util.List;

import org.springframework.stereotype.Repository;

import com.iat.results.entity.IAT;

@Repository
public class TestRepository extends JpaRepository<Long, IAT> {

	public List<?> findEncryptionKeyColumns(Long testId) {
		return entityManager.createNativeQuery(
				"select salt, nonce, tag, rsa_params from test_encryption_keys where TestID = :testId")
				.setParameter("testId", testId)
				.getResultList();
	}
}

