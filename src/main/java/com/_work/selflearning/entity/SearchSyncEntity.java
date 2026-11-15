package com._work.selflearning.entity;

import java.time.LocalDateTime;

public class SearchSyncEntity {
    public Long sync_id;
    public Long question_id;
    public String operation;
    public String status;
    public Integer attempt_count;
    public String last_error;
    public LocalDateTime created_at;
    public LocalDateTime updated_at;
}
