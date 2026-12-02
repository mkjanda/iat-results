package com.iat.results.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import com.iat.results.repository.ResultIdempotencyRepository;
import com.iat.results.entity.TestResults;
import com.iat.results.repository.TestResultsRepository;


@Service
public class Repositories {

	@Autowired
	private TestResultsRepository testResultsRepository;
	@Autowired 
	private ResultIdempotencyRepository resultIdempotencyRepository;

	public TestResults getResultByResultId(Long resultId) {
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

}
