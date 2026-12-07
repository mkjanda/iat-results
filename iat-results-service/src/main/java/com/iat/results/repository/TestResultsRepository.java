package com.iat.results.repository;

import org.springframework.stereotype.Repository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.util.List;
import com.iat.results.entity.TestResults;

@Repository
public class TestResultsRepository extends JpaRepository<Long, TestResults> {

    public List<TestResults> getByTestId(Long testId, int page, int size) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<TestResults> query = cb.createQuery(TestResults.class);
        Root<TestResults> root = query.from(TestResults.class);
        query.select(root).where(cb.equal(root.get("testId"), testId)).orderBy(cb.desc(root.get("adminTime")));
        return entityManager.createQuery(query).setFirstResult(page * size).setMaxResults(size).getResultList();
    }

    public long getTestResultsCount(Long testId) {
        CriteriaBuilder criteriaBuilder = entityManager.getCriteriaBuilder();
        CriteriaQuery<Long> criteriaQuery = criteriaBuilder.createQuery(Long.class);
        Root<TestResults> root = criteriaQuery.from(TestResults.class);
        criteriaQuery.select(criteriaBuilder.count(root));
        criteriaQuery.where(criteriaBuilder.equal(root.get("testId"), testId));
        return entityManager.createQuery(criteriaQuery).getSingleResult();
    }
}
