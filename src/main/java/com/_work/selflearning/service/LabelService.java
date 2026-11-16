package com._work.selflearning.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com._work.selflearning.entity.LabelStat;
import com._work.selflearning.entity.TagEntity;
import com._work.selflearning.repositoty.LabelRepository;

/** 标签业务：列表、搜索、创建（同名幂等）、改名、删除、合并、题目数统计。 */
@Service
public class LabelService {
    private final LabelRepository labelRepo;

    public LabelService(LabelRepository labelRepo) {
        this.labelRepo = labelRepo;
    }

    public List<TagEntity> list(Long userid) {
        return labelRepo.list(userid);
    }

    public List<TagEntity> search(Long userid, String keyword) {
        return labelRepo.search(userid, keyword);
    }

    /** 创建标签；同名已存在时返回已有的那个。 */
    public TagEntity create(Long userid, String name) {
        return labelRepo.create(userid, name);
    }

    public boolean rename(Long userid, Long tagId, String name) {
        return labelRepo.rename(userid, tagId, name);
    }

    public boolean delete(Long userid, Long tagId) {
        return labelRepo.delete(userid, tagId);
    }

    /** 把源标签下的题目并入目标标签，然后删掉源标签。 */
    public boolean merge(Long userid, Long fromTagId, Long toTagId) {
        return labelRepo.merge(userid, fromTagId, toTagId);
    }

    public List<LabelStat> statistics(Long userid) {
        return labelRepo.statistics(userid);
    }
}
