package com.iat.results.service;

import com.iat.results.entity.TestResults;

public interface IRepositories {

	TestResults getTest(Long resultId);

	TestResults mergeTest(TestResults testResults);

}
