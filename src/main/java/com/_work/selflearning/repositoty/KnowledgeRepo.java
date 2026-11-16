package com._work.selflearning.repositoty;

import java.util.List;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.KnowledgeStat;
import com._work.selflearning.mapper.KnowledgeMapper;

/**
 * 知识点域数据访问：knowledgepoint + questionknowledgepoint。
 *
 * 与标签的区别：知识点是结构化维度，供学情统计与抽题使用，
 * 所以这里额外提供掌握度聚合（statistics）。
 */
@Repository
public class KnowledgeRepo {
    private final KnowledgeMapper knowledgeMapper;

    public KnowledgeRepo(KnowledgeMapper knowledgeMapper) {
        this.knowledgeMapper = knowledgeMapper;
    }

    /** 当前学生可见的知识点（自己的 + 系统预置）。 */
    public List<KnowledgePointEntity> list(Long userid) {
        return knowledgeMapper.listKnowledgePoints(userid);
    }

    /** 只取自己创建的知识点。 */
    public List<KnowledgePointEntity> listMine(Long userid) {
        return knowledgeMapper.listOwnKnowledgePoints(userid);
    }

    /** 名称模糊搜索；关键词为空时退化为全量列表。 */
    public List<KnowledgePointEntity> search(Long userid, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return knowledgeMapper.listKnowledgePoints(userid);
        }
        return knowledgeMapper.searchKnowledgePoints(userid, keyword.trim());
    }

    /** 知识点掌握度，按得分率升序（薄弱知识点在前，没做过的排最后）。 */
    public List<KnowledgeStat> statistics(Long userid) {
        return knowledgeMapper.statistics(userid);
    }

    /** 创建知识点；同名已存在时返回已有的，保证重复提交幂等。 */
    @Transactional
    public KnowledgePointEntity create(Long userid, String name) {
        String normalized = normalize(name);
        KnowledgePointEntity existing = knowledgeMapper.getKnowledgePointByName(userid, normalized);
        if (existing != null) {
            return existing;
        }
        KnowledgePointEntity point = new KnowledgePointEntity();
        point.userid = userid;
        point.name = normalized;
        knowledgeMapper.newKnowledgePoint(point);
        return point;
    }

    @Transactional
    public boolean rename(Long userid, Long knowledgePointId, String name) {
        return knowledgeMapper.updateKnowledgePointName(userid, knowledgePointId, normalize(name)) > 0;
    }

    /** 删除自己的知识点，同时清掉题目关联；系统知识点不会被删掉。 */
    @Transactional
    public boolean delete(Long userid, Long knowledgePointId) {
        if (!isOwned(userid, knowledgePointId)) {
            return false;
        }
        knowledgeMapper.deleteQuestionKnowledgePointsByKnowledgePoint(knowledgePointId);
        return knowledgeMapper.deleteKnowledgePoint(userid, knowledgePointId) > 0;
    }

    private boolean isOwned(Long userid, Long knowledgePointId) {
        KnowledgePointEntity point = knowledgeMapper.getKnowledgePoint(userid, knowledgePointId);
        return point != null && userid.equals(point.userid);
    }

    private static String normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("知识点名不能为空");
        }
        return name.trim();
    }
}
