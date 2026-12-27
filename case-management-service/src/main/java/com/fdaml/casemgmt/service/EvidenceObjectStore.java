package com.fdaml.casemgmt.service;

public interface EvidenceObjectStore {
    void put(String key, byte[] bytes);
    byte[] get(String key, int maxBytes);
    void delete(String key);
}
