package com.sonora.model;

import com.sonora.util.JsonUtil.JsonSerializable;

public interface Persistable extends JsonSerializable {
    long getId();
    void setId(long id);
}
