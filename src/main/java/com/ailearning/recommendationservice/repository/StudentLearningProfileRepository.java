package com.ailearning.recommendationservice.repository;

import com.ailearning.recommendationservice.entity.StudentLearningProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentLearningProfileRepository extends JpaRepository<StudentLearningProfileEntity, Long> {
}
