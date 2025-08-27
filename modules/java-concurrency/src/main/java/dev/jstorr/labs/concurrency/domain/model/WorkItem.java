package dev.jstorr.labs.concurrency.domain.model;


public record WorkItem(String id, int complexityMs, String url) {}
