package com.autojobapply.resume.storage;

public interface ObjectStorageClient {
    void upload(String path, byte[] content, String contentType);

    byte[] download(String path);
}
