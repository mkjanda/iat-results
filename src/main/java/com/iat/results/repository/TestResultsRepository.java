package com.iat.results.repository;

import org.springframework.stereotype.Repository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.util.List;
import com.iat.results.entity.TestResults;

@Repository
public class TestResultsRepository extends JpaRepository<Long, TestResults> {

    public List<TestResults> getByTestId(Long testId) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<TestResults> query = cb.createQuery(TestResults.class);
        Root<TestResults> root = query.from(TestResults.class);
        query.select(root).where(cb.equal(root.get("testId"), testId));
        return entityManager.createQuery(query).getResultList();
    }
}
