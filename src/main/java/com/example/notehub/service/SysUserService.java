package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.dto.ChangePasswordDTO;
import com.example.notehub.dto.ChangeUsernameDTO;
import com.example.notehub.dto.SysUserDTO;
import com.example.notehub.dto.UpdateProfileDTO;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.vo.SysUserVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SysUserService {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;

    public SysUserService(SysUserMapper sysUserMapper, PasswordEncoder passwordEncoder) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public List<SysUserVO> getUserList() {

        //创建查询条件
        QueryWrapper<SysUser> queryWrapper = new QueryWrapper<>();

        //指定需要查询的数据库字段，不查询 password
        queryWrapper.select(
                "id",
                "username",
                "nickname",
                "email",
                "created_at"
        );

        //查询数据库，得到 SysUser 实体集合
        List<SysUser> users = sysUserMapper.selectList(queryWrapper);

        //创建 VO 集合
        List<SysUserVO> userVOList = new ArrayList<>();

        //将每个 SysUser 转换成 SysUserVO
        for (SysUser user : users) {

            SysUserVO userVO = new SysUserVO();

            userVO.setId(user.getId());
            userVO.setUsername(user.getUsername());
            userVO.setNickname(user.getNickname());
            userVO.setEmail(user.getEmail());
            userVO.setCreatedAt(user.getCreatedAt());

            userVOList.add(userVO);
        }

        //返回 VO 集合
        return userVOList;
    }

    /**
     * 新增用户
     */
    public void addUser(SysUserDTO dto) {

        //检查用户名是否已经存在
        QueryWrapper<SysUser> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", dto.getUsername());

        Long count = sysUserMapper.selectCount(queryWrapper);

        if (count > 0) {
            //使用业务异常代替裸 RuntimeException，携带统一的错误码，
            //后续全局异常处理器可以根据 ErrorCode 生成结构化的错误响应
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        //创建密码加密器（注入统一的 PasswordEncoder，与登录校验保持一致）
        //创建用户实体对象
        SysUser user = new SysUser();

        user.setUsername(dto.getUsername());

        //不能直接保存明文密码，先进行 BCrypt 加密
        user.setPassword(passwordEncoder.encode(dto.getPassword()));

        user.setNickname(dto.getNickname());
        user.setEmail(dto.getEmail());
        user.setCreatedAt(OffsetDateTime.now());

        //保存到数据库
        //数据库唯一约束是最终兜底：并发场景下两个请求可能同时通过上面的 selectCount 检查，
        //重复数据会被数据库唯一约束拒绝并抛出 DuplicateKeyException，
        //这里统一转换成业务异常，避免数据库错误直接暴露给调用方
        try {
            sysUserMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }
    }

    /**
     * 根据用户名查询用户（含敏感信息，仅供内部使用）。
     */
    public SysUser findByUsername(String username) {
        QueryWrapper<SysUser> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        return sysUserMapper.selectOne(queryWrapper);
    }

    /**
     * 根据用户名查询用户 VO（不含 password）。
     */
    public SysUserVO getUserVOByUsername(String username) {
        SysUser user = findByUsername(username);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return toVO(user);
    }

    /**
     * 修改当前用户个人信息（昵称、邮箱）。
     */
    public SysUserVO updateProfile(String username, UpdateProfileDTO dto) {
        SysUser user = findByUsername(username);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        // 只更新传入的字段，未传的保持不变
        if (dto.getNickname() != null) {
            user.setNickname(dto.getNickname());
        }
        if (dto.getEmail() != null) {
            user.setEmail(dto.getEmail());
        }
        sysUserMapper.updateById(user);
        return toVO(user);
    }

    /**
     * 修改当前登录用户名。
     *
     * <p>流程：校验新用户名未被占用 → 更新用户名。
     * 用户名重复时抛出 USERNAME_ALREADY_EXISTS；数据库唯一约束作为并发兜底。</p>
     */
    public SysUserVO changeUsername(String currentUsername, ChangeUsernameDTO dto) {
        String newUsername = dto.getUsername();

        // 若新用户名与当前用户名相同，直接返回当前信息，避免触发唯一约束误报
        if (currentUsername.equals(newUsername)) {
            return getUserVOByUsername(currentUsername);
        }

        // 检查新用户名是否已被其他用户占用
        SysUser existing = findByUsername(newUsername);
        if (existing != null) {
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        SysUser user = findByUsername(currentUsername);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        user.setUsername(newUsername);
        try {
            sysUserMapper.updateById(user);
        } catch (DuplicateKeyException e) {
            // 并发场景下唯一约束兜底
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }
        return toVO(user);
    }

    /**
     * 修改当前用户密码。
     *
     * <p>流程：校验旧密码是否正确 → 加密新密码 → 更新。
     * 旧密码错误时抛出 OLD_PASSWORD_INCORRECT，避免任何人都能直接改密码。</p>
     */
    public void changePassword(String username, ChangePasswordDTO dto) {
        SysUser user = findByUsername(username);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        // 校验旧密码：matches 内部会从哈希中取出盐重新计算比对
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.OLD_PASSWORD_INCORRECT);
        }
        // 加密新密码并更新
        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        sysUserMapper.updateById(user);
    }

    /**
     * 实体转 VO（只暴露安全字段，不含 password）。
     */
    private SysUserVO toVO(SysUser user) {
        SysUserVO vo = new SysUserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}

