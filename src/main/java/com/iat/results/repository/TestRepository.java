package com.iat.results.repository;


import org.springframework.stereotype.Repository;

import com.iat.results.entity.IAT;

@Repository
public class TestRepository extends JpaRepository<Long, IAT> {
}

