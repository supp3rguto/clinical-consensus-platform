package br.ufu.facom.controlplane.domain;

public enum JobStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    PARTIAL_FAILURE,
    FAILED
}