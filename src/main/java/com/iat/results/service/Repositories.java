package com.iat.results.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import com.iat.results.entity.TestResults;
import com.iat.results.repository.TestRepository;


@Service
public class Repositories implements IRepositories {

	@Autowired
	private TestRepository testRepository;

	@Override
	public TestResults getTest(Long resultId) {
		return testRepository.get(resultId);
	}

	@Override
	public TestResults mergeTest(TestResults testResults) {
		return testRepository.update(testResults);
	}

}
