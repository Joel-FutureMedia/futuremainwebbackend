package com.futuremedia.repositories;

import com.futuremedia.models.JobApplication;
import com.futuremedia.models.Vacancy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    List<JobApplication> findByVacancyOrderByAppliedDateDesc(Vacancy vacancy);

    List<JobApplication> findAllByOrderByAppliedDateDesc();

    @Query("SELECT j FROM job_applications j JOIN FETCH j.vacancy WHERE j.id = :id")
    Optional<JobApplication> findWithVacancyById(@Param("id") Long id);

    @Query("SELECT j FROM job_applications j WHERE LOWER(j.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(j.surname) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(j.email) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(j.telephone) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(j.highestQualification) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<JobApplication> searchApplicants(@Param("keyword") String keyword);
}
