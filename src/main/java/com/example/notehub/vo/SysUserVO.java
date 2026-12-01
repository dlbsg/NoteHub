
package com.example.notehub.vo;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class SysUserVO {

    private Long id;

    private String username;

    private String nickname;

    private String email;

    private OffsetDateTime createdAt;
}

