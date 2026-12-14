package com.sonora.model;

import java.time.Instant;

public abstract class BaseEntity implements Persistable {
    protected long id;
    protected Instant createdAt = Instant.now();

    @Override
    public long getId() { return id; }

    @Override
    public void setId(long id) { this.id = id; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
