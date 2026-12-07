package com.iat.results.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.List;
import java.util.Objects;
import com.iat.results.repository.ResultIdempotencyRepository;
import com.iat.results.repository.TestRepository;
import com.iat.results.entity.TestResults;
import com.iat.results.exception.ForbiddenException;
import com.iat.results.exception.IdempotencyConflictException;
import com.iat.results.exception.NoSuchTestException;
import com.iat.results.repository.TestResultsRepository;
import org.springframework.transaction.annotation.Transactional;
import com.iat.results.entity.ResultIdempotency;
import com.iat.results.entity.IAT;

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

	@Transactional
	public TestResults storeResultPost(String idempotencyKey, Long clientId, TestResults testResults) {
		IAT test = testRepository.get(testResults.getTestId());
		if (test == null) {
			throw new NoSuchTestException("Test not found");
		}
		else if (test.getClientId() != clientId) {
			throw new ForbiddenException("Test not found");
		}
		ResultIdempotency resultIdempotency = resultIdempotencyRepository.get(new ResultIdempotency.Key(idempotencyKey, clientId));
		if (resultIdempotency != null) {
			if (!Objects.equals(resultIdempotency.getTestId(), testResults.getTestId())) {
				throw new IdempotencyConflictException("Idempotency key already exists for test  " + resultIdempotency.getTestId());
			} else {
				return testResultsRepository.get(resultIdempotency.getResultId());
			}
		}
		testResults = testResultsRepository.merge(testResults);
		resultIdempotencyRepository.add(new ResultIdempotency(idempotencyKey, clientId, testResults.getResultId(), testResults.getTestId()));
		return testResults;
	}

	@Transactional
	public long getTestResultsCount(Long testId) {
		return testResultsRepository.getTestResultsCount(testId);
	}


	@Transactional
	public IAT getTestById(Long testId) {
		return testRepository.get(testId);
	}

	@Transactional
	public List<TestResults> getTestResults(Long testId, Long clientId, int page, int size) {
		IAT test = testRepository.get(testId);
		if (test == null || !Objects.equals(clientId, test.getClientId())) {
			return null;
		}
		return testResultsRepository.getByTestId(testId, page, size);
	}

	@Transactional
	public TestResults getTestResult(Long resultId, Long clientId) {
		TestResults result = testResultsRepository.get(resultId);
		if (result == null) {
			return null;
		}
		IAT test = testRepository.get(result.getTestId());
		if (test == null || !Objects.equals(clientId, test.getClientId())) {
			return null;
		}
		return result;
	}
}
