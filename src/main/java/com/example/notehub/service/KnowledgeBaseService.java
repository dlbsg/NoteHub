package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.dto.KnowledgeBaseCreateDTO;
import com.example.notehub.dto.KnowledgeBaseUpdateDTO;
import com.example.notehub.entity.KnowledgeBase;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.KnowledgeBaseMapper;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.vo.KnowledgeBaseVO;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 知识库业务服务。
 *
 * <p>核心业务规则：
 * <ul>
 *   <li><b>用户隔离</b>：所有查询/修改/删除都限定在「当前登录用户」范围内，
 *       用户只能操作自己的知识库，访问别人的知识库会返回 404（不存在）或 403（无权）。</li>
 *   <li><b>软删除</b>：删除操作只是把 deleted 置 1，不物理删除数据，
 *       列表查询默认只返回未删除的知识库。</li>
 *   <li><b>名称允许重名</b>：同一用户下知识库名称不做唯一约束（产品决策）。</li>
 * </ul>
 */
@Service
public class KnowledgeBaseService {

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final SysUserMapper sysUserMapper;

    public KnowledgeBaseService(KnowledgeBaseMapper knowledgeBaseMapper,
                                SysUserMapper sysUserMapper) {
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.sysUserMapper = sysUserMapper;
    }

    /**
     * 创建知识库。
     *
     * @param username 当前登录用户名
     * @param dto      创建参数
     * @return 创建后的知识库 VO
     */
    public KnowledgeBaseVO create(String username, KnowledgeBaseCreateDTO dto) {
        Long userId = resolveUserId(username);

        KnowledgeBase kb = new KnowledgeBase();
        kb.setUserId(userId);
        kb.setName(dto.getName());
        kb.setDescription(dto.getDescription());
        kb.setIcon(dto.getIcon());
        kb.setDocumentCount(0);
        kb.setStatus(1);
        kb.setDeleted(0);
        kb.setCreatedAt(OffsetDateTime.now());
        kb.setUpdatedAt(OffsetDateTime.now());

        knowledgeBaseMapper.insert(kb);
        return toVO(kb);
    }

    /**
     * 查询当前用户的知识库列表（仅未删除的）。
     */
    public List<KnowledgeBaseVO> list(String username) {
        Long userId = resolveUserId(username);

        QueryWrapper<KnowledgeBase> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId)
               .eq("deleted", 0)
               .orderByDesc("updated_at");

        List<KnowledgeBase> list = knowledgeBaseMapper.selectList(wrapper);
        List<KnowledgeBaseVO> result = new ArrayList<>();
        for (KnowledgeBase kb : list) {
            result.add(toVO(kb));
        }
        return result;
    }

    /**
     * 查询单个知识库详情（只能查自己的、未删除的）。
     */
    public KnowledgeBaseVO getById(String username, Long id) {
        KnowledgeBase kb = getOwnedKnowledgeBase(username, id);
        return toVO(kb);
    }

    /**
     * 修改知识库（只能改自己的、未删除的）。
     *
     * <p>名称、描述、图标均可选，传入 null 表示不修改。</p>
     */
    public KnowledgeBaseVO update(String username, Long id, KnowledgeBaseUpdateDTO dto) {
        KnowledgeBase kb = getOwnedKnowledgeBase(username, id);

        if (dto.getName() != null) {
            kb.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            kb.setDescription(dto.getDescription());
        }
        if (dto.getIcon() != null) {
            kb.setIcon(dto.getIcon());
        }
        kb.setUpdatedAt(OffsetDateTime.now());

        knowledgeBaseMapper.updateById(kb);
        return toVO(kb);
    }

    /**
     * 删除知识库（软删除，只能删自己的、未删除的）。
     */
    public void delete(String username, Long id) {
        KnowledgeBase kb = getOwnedKnowledgeBase(username, id);

        kb.setDeleted(1);
        kb.setUpdatedAt(OffsetDateTime.now());
        knowledgeBaseMapper.updateById(kb);
    }

    /**
     * 根据用户名解析出用户 ID。
     *
     * <p>知识库表用 user_id 关联用户，而当前 SecurityContext 里只有 username，
     * 因此先查 sys_user 表拿到 userId。用户不存在时抛业务异常。</p>
     */
    private Long resolveUserId(String username) {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        wrapper.eq("username", username);
        SysUser user = sysUserMapper.selectOne(wrapper);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user.getId();
    }

    /**
     * 获取当前用户名下、未删除的知识库；否则抛出对应异常。
     *
     * <p>安全策略：查不到（含被删、不属于自己）统一按「无权访问」处理，
     * 避免通过报错信息泄露知识库是否存在。</p>
     */
    private KnowledgeBase getOwnedKnowledgeBase(String username, Long id) {
        Long userId = resolveUserId(username);

        QueryWrapper<KnowledgeBase> wrapper = new QueryWrapper<>();
        wrapper.eq("id", id)
               .eq("user_id", userId)
               .eq("deleted", 0);
        KnowledgeBase kb = knowledgeBaseMapper.selectOne(wrapper);
        if (kb == null) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_FORBIDDEN);
        }
        return kb;
    }

    /**
     * 实体转 VO（不含 deleted 等内部字段）。
     */
    private KnowledgeBaseVO toVO(KnowledgeBase kb) {
        KnowledgeBaseVO vo = new KnowledgeBaseVO();
        vo.setId(kb.getId());
        vo.setUserId(kb.getUserId());
        vo.setName(kb.getName());
        vo.setDescription(kb.getDescription());
        vo.setIcon(kb.getIcon());
        vo.setDocumentCount(kb.getDocumentCount());
        vo.setCreatedAt(kb.getCreatedAt());
        vo.setUpdatedAt(kb.getUpdatedAt());
        return vo;
    }
}
