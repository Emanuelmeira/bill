package com.bill.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("pj_submissions")
public record PjSubmission(@Id String id, String fingerprint, Instant sentAt) {}
