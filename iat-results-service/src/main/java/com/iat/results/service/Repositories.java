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
import com.iat.results.crypto.StoredBinary;
import com.iat.results.dto.EncryptionKeyResponse;
import java.sql.Blob;
import java.sql.SQLException;
import java.util.Base64;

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

	@Transactional(readOnly = true)
	public EncryptionKeyResponse getEncryptionKey(Long testId, Long clientId) {
		IAT test = testRepository.get(testId);
		if (test == null || !Objects.equals(clientId, test.getClientId())) {
			return null;
		}
		List<?> rows = testRepository.findEncryptionKeyColumns(testId);
		if (rows.isEmpty()) {
			return null;
		}
		Object[] columns = columnsOf(rows.get(0));
		if (columns == null || columns.length < 4) {
			return null;
		}
		byte[] saltStored = asBytes(columns[0]);
		byte[] nonceStored = asBytes(columns[1]);
		byte[] tagStored = asBytes(columns[2]);
		byte[] rsaStored = asBytes(columns[3]);
		boolean expanded = saltStored.length != 16;
		byte[] salt = StoredBinary.originalBytes(saltStored, 16);
		byte[] nonce = StoredBinary.originalBytes(nonceStored, 12);
		byte[] tag = StoredBinary.originalBytes(tagStored, 16);
		byte[] rsa = expanded ? StoredBinary.originalBytes(rsaStored, -1) : rsaStored;
		if (salt.length != 16 || nonce.length != 12 || tag.length != 16 || rsa.length == 0) {
			return null;
		}
		Base64.Encoder encoder = Base64.getEncoder();
		return new EncryptionKeyResponse(testId, encoder.encodeToString(salt), encoder.encodeToString(nonce),
				encoder.encodeToString(tag), encoder.encodeToString(rsa));
	}

	private static Object[] columnsOf(Object row) {
		if (row instanceof Object[] columns) {
			return columns;
		}
		return null;
	}

	private static byte[] asBytes(Object value) {
		if (value == null) {
			return new byte[0];
		}
		if (value instanceof byte[] raw) {
			return raw;
		}
		if (value instanceof Blob blob) {
			try {
				return blob.getBytes(1, (int) blob.length());
			} catch (SQLException ex) {
				throw new IllegalStateException("Could not read an encryption key column", ex);
			}
		}
		throw new IllegalStateException("Unexpected encryption key column type " + value.getClass().getName());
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
