package com.shzm.storage;

import java.io.InputStream;

public interface StorageService {

    String store(String key, InputStream inputStream, long contentLength, String contentType);

    InputStream get(String key);

    void delete(String key);
}
