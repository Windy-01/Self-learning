package com._work.selflearning.repositoty;

import java.util.List;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com._work.selflearning.entity.LabelStat;
import com._work.selflearning.entity.TagEntity;
import com._work.selflearning.mapper.LabellMapper;

/**
 * 标签域数据访问：tag + questiontag。
 *
 * 标签是学生私有数据（userid = 0 为系统预置）：
 * 读取包含系统标签，改名/删除/合并只允许操作自己的标签。
 */
@Repository
public class LabelRepository {
    private final LabellMapper labelMapper;

    public LabelRepository(LabellMapper labelMapper) {
        this.labelMapper = labelMapper;
    }

    /** 当前学生可见的标签（自己的 + 系统预置）。 */
    public List<TagEntity> list(Long userid) {
        return labelMapper.listTags(userid);
    }

    /** 名称模糊搜索；关键词为空时退化为全量列表。 */
    public List<TagEntity> search(Long userid, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return labelMapper.listTags(userid);
        }
        return labelMapper.searchTags(userid, keyword.trim());
    }

    /** 每个标签下的题目数量，按题目数倒序（管理端统计）。 */
    public List<LabelStat> statistics(Long userid) {
        return labelMapper.statistics(userid);
    }

    /**
     * 创建标签；同名标签已存在时直接返回已有的，保证重复提交幂等。
     * 只和自己的标签判重，系统标签同名不冲突（唯一键是 userid + name）。
     */
    @Transactional
    public TagEntity create(Long userid, String name) {
        String normalized = normalize(name);
        TagEntity existing = labelMapper.getTagByName(userid, normalized);
        if (existing != null) {
            return existing;
        }
        TagEntity tag = new TagEntity();
        tag.userid = userid;
        tag.name = normalized;
        labelMapper.newTag(tag);
        return tag;
    }

    @Transactional
    public boolean rename(Long userid, Long tagId, String name) {
        return labelMapper.updateTagName(userid, tagId, normalize(name)) > 0;
    }

    /** 删除自己的标签，同时清掉题目关联；系统标签不会被删掉。 */
    @Transactional
    public boolean delete(Long userid, Long tagId) {
        if (!isOwned(userid, tagId)) {
            return false;
        }
        labelMapper.deleteQuestionTagsByTag(tagId);
        return labelMapper.deleteTag(userid, tagId) > 0;
    }

    /**
     * 合并标签：把源标签上的题目整体迁到目标标签，然后删掉源标签。
     * 源标签必须是自己的；目标标签可以是系统标签（等于把自己的题目并入公共标签）。
     */
    @Transactional
    public boolean merge(Long userid, Long fromTagId, Long toTagId) {
        if (fromTagId == null || toTagId == null || fromTagId.equals(toTagId)) {
            return false;
        }
        if (!isOwned(userid, fromTagId) || labelMapper.getTag(userid, toTagId) == null) {
            return false;
        }
        labelMapper.moveQuestionTags(fromTagId, toTagId);
        labelMapper.deleteQuestionTagsByTag(fromTagId);
        return labelMapper.deleteTag(userid, fromTagId) > 0;
    }

    private boolean isOwned(Long userid, Long tagId) {
        TagEntity tag = labelMapper.getTag(userid, tagId);
        return tag != null && userid.equals(tag.userid);
    }

    private static String normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("标签名不能为空");
        }
        return name.trim();
    }
}
