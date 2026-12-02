package com.campus.trade.modules.auth.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.common.core.AjaxResult;
import com.campus.trade.common.exception.ServiceException;
import com.campus.trade.common.utils.SecurityUtils;
import com.campus.trade.framework.security.LoginUser;
import com.campus.trade.framework.security.TokenService;
import com.campus.trade.modules.auth.dto.LoginBody;
import com.campus.trade.modules.auth.dto.RegisterBody;
import com.campus.trade.modules.system.domain.SysUser;
import com.campus.trade.modules.system.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthController(SysUserMapper userMapper, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public AjaxResult register(@RequestBody @Valid RegisterBody body) {
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserName, body.username()));
        if (count != null && count > 0) {
            throw new ServiceException(409, "用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUserName(body.username());
        user.setNickName(body.nickName());
        user.setPassword(passwordEncoder.encode(body.password()));
        user.setRole("USER");
        user.setStatus(1);
        userMapper.insert(user);
        return AjaxResult.success("注册成功");
    }

    @Operation(summary = "登录")
    @PostMapping("/login")
    public AjaxResult login(@RequestBody @Valid LoginBody body) {
        SysUser user = userMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserName, body.username()));
        if (user == null || !passwordEncoder.matches(body.password(), user.getPassword())) {
            throw new ServiceException(401, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new ServiceException(403, "账号已被禁用");
        }
        String token = tokenService.createToken(new LoginUser(user));
        return AjaxResult.success().put("token", token).put("user", user);
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public AjaxResult me() {
        return AjaxResult.success(userMapper.selectById(SecurityUtils.getUserId()));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public AjaxResult logout() {
        tokenService.delLoginUser(SecurityUtils.getLoginUser().getToken());
        return AjaxResult.success();
    }
}
