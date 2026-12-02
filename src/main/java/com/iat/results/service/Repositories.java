package com.iat.results.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import com.iat.results.repository.ResultIdempotencyRepository;
import com.iat.results.repository.TestRepository;
import com.iat.results.entity.TestResults;
import com.iat.results.repository.TestResultsRepository;
import org.springframework.transaction.annotation.Transactional;
import com.iat.results.entity.ResultIdempotency;
import com.iat.results.exceptions.IdempotencyConflictException;
import com.iat.results.entity.IAT;
import com.iat.results.exceptions.NoSuchTestException;
import com.iat.results.exceptions.ForbiddenException;

@Service
public class Repositories {

	@Autowired
	private TestResultsRepository testResultsRepository;
	@Autowired 
	private ResultIdempotencyRepository resultIdempotencyRepository;
	@Autowired
	private TestRepository testRepository;

	public TestResults getResultById(Long resultId) {
		return testResultsRepository.get(resultId);
	}

	public void mergeResult(TestResults testResults) {
		testResultsRepository.merge(testResults);
	}

	public boolean keyExists(String idempotencyKey, Long clientId) {
		return resultIdempotencyRepository.keyExists(idempotencyKey, clientId);
	}

	public void saveKey(String idempotencyKey, Long clientId, Long resultId) {
		resultIdempotencyRepository.saveKey(idempotencyKey, clientId, resultId);
	}

	@Transactional
	public TestResults storeResultPost(String idempotencyKey, Long clientId, Long resultId, TestResults testResults) {
		IAT test = testRepository.get(testResults.getTestId());
		if (test == null) {
			throw new NoSuchTestException("Test not found");
		}
		else if (test.getClientId() != clientId) {
			throw new ForbiddenException("Test not found");
		}
		ResultIdempotency resultIdempotency = resultIdempotencyRepository.get(new ResultIdempotency.Key(idempotencyKey, clientId));
		if (resultIdempotency != null) {
			if (resultIdempotency.getResultId() != resultId) {
				throw new IdempotencyConflictException("Idempotency key already exists for result " + resultIdempotency.getResultId());
			} else {
				return testResultsRepository.get(resultIdempotency.getResultId());
			}
		}
		resultIdempotencyRepository.saveKey(idempotencyKey, clientId, resultId);
		return testResultsRepository.merge(testResults);
	}

}
