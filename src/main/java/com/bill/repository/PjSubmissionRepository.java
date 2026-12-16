package com.bill.repository;

import com.bill.model.PjSubmission;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PjSubmissionRepository extends MongoRepository<PjSubmission, String> {}
