package com.bill.repository;

import com.bill.model.PjEntry;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PjEntryRepository extends MongoRepository<PjEntry, String> {}
