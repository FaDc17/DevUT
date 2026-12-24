package com.devut.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "luma_import_checkpoints")
public class LumaImportCheckpoint {
    @Id
    @Column(name = "source_key", length = 50)
    private String sourceKey;

    @Column(name = "etag", columnDefinition = "TEXT")
    private String etag;

    @Column(name = "last_modified", columnDefinition = "TEXT")
    private String lastModified;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    public String getSourceKey() {
        return sourceKey;
    }

    public void setSourceKey(String sourceKey) {
        this.sourceKey = sourceKey;
    }

    public String getEtag() {
        return etag;
    }

    public void setEtag(String etag) {
        this.etag = etag;
    }

    public String getLastModified() {
        return lastModified;
    }

    public void setLastModified(String lastModified) {
        this.lastModified = lastModified;
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash(String contentHash) {
        this.contentHash = contentHash;
    }
}
