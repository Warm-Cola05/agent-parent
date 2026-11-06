package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.skill.AiSkillPageReqVO;
import com.szb.agent.admin.domain.AiSkill;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * AI 动态技能 Mapper
 */
@Mapper
public interface AiSkillMapper extends BaseMapperX<AiSkill> {

    default PageResult<AiSkill> selectPage(AiSkillPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiSkill>()
                .likeIfPresent(AiSkill::getName, reqVO.getName())
                .eqIfPresent(AiSkill::getScriptType, reqVO.getScriptType())
                .eqIfPresent(AiSkill::getStatus, reqVO.getStatus())
                .betweenIfPresent(AiSkill::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AiSkill::getId));
    }

    default AiSkill selectByName(String name) {
        return selectOne(AiSkill::getName, name);
    }

    default List<AiSkill> selectListByStatus(Integer status) {
        return selectList(new LambdaQueryWrapperX<AiSkill>()
                .eq(AiSkill::getStatus, status)
                .orderByDesc(AiSkill::getId));
    }

    /**
     * 物理删除指定的技能记录，避免 MyBatis-Plus 逻辑删除残留记录占用 uk_name 唯一索引
     */
    @org.apache.ibatis.annotations.Delete("DELETE FROM ai_skill WHERE id = #{id}")
    int physicalDeleteById(@org.apache.ibatis.annotations.Param("id") Long id);

    /**
     * 清理指定编码的逻辑删除历史记录，释放 uk_name 唯一索引
     */
    @org.apache.ibatis.annotations.Delete("DELETE FROM ai_skill WHERE name = #{name} AND deleted = 1")
    int deleteSoftDeletedByName(@org.apache.ibatis.annotations.Param("name") String name);

    /**
     * 忽略逻辑删除标记，查询任何状态下的同名记录
     */
    @org.apache.ibatis.annotations.Select("SELECT * FROM ai_skill WHERE name = #{name} LIMIT 1")
    AiSkill selectByNameAnyStatus(@org.apache.ibatis.annotations.Param("name") String name);

}
