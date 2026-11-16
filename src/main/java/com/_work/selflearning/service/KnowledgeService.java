package com._work.selflearning.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.KnowledgeStat;
import com._work.selflearning.repositoty.KnowledgeRepo;

/** 知识点业务：列表、搜索、创建（同名幂等）、改名、删除、掌握度统计。 */
@Service
public class KnowledgeService {
    private final KnowledgeRepo knowledgeRepo;

    public KnowledgeService(KnowledgeRepo knowledgeRepo) {
        this.knowledgeRepo = knowledgeRepo;
    }

    /** 自己的 + 系统预置。 */
    public List<KnowledgePointEntity> list(Long userid) {
        return knowledgeRepo.list(userid);
    }

    /** 只取自己创建的。 */
    public List<KnowledgePointEntity> listMine(Long userid) {
        return knowledgeRepo.listMine(userid);
    }

    public List<KnowledgePointEntity> search(Long userid, String keyword) {
        return knowledgeRepo.search(userid, keyword);
    }

    /** 掌握度：按得分率升序，薄弱的排在前面，没做过的 scoreRate 为 null 排在最后。 */
    public List<KnowledgeStat> statistics(Long userid) {
        return knowledgeRepo.statistics(userid);
    }

    public KnowledgePointEntity create(Long userid, String name) {
        return knowledgeRepo.create(userid, name);
    }

    public boolean rename(Long userid, Long knowledgePointId, String name) {
        return knowledgeRepo.rename(userid, knowledgePointId, name);
    }

    public boolean delete(Long userid, Long knowledgePointId) {
        return knowledgeRepo.delete(userid, knowledgePointId);
    }
}
