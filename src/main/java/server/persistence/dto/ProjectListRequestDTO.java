package server.persistence.dto;

public record ProjectListRequestDTO(int category, int fundingStatus, int sort, String keyword) {
    public ProjectListRequestDTO(int category, int fundingStatus, int sort) {
        this(category, fundingStatus, sort, "");
    }
}