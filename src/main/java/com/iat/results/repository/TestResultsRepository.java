package com.iat.results.repository;

import org.springframework.stereotype.Repository;

import com.iat.results.entity.TestResults;

@Repository
public class TestResultsRepository extends JpaRepository<Long, TestResults> {
}
