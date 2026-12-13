package global.protocol.dto;

public record GetProjectImageRequest(long projectId, Long imageId) {
    public GetProjectImageRequest(long projectId) {
        this(projectId, null);
    }
}