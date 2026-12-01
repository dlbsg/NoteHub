package com.example.notehub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.notehub.common.BusinessException;
import com.example.notehub.common.ErrorCode;
import com.example.notehub.dto.SysUserDTO;
import com.example.notehub.entity.SysUser;
import com.example.notehub.mapper.SysUserMapper;
import com.example.notehub.vo.SysUserVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SysUserService {

    private final SysUserMapper sysUserMapper;

    public SysUserService(SysUserMapper sysUserMapper) {
        this.sysUserMapper = sysUserMapper;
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

        //创建密码加密器
        BCryptPasswordEncoder passwordEncoder =
                new BCryptPasswordEncoder();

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

}

