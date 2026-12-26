package cn.training.ticketing.auth.service.impl;

import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.auth.mapper.AuthUserMapper;
import cn.training.ticketing.auth.service.AuthService;
import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.enums.UserRole;
import cn.training.ticketing.common.dto.LoginDTO;
import cn.training.ticketing.common.dto.RegisterDTO;
import cn.training.ticketing.common.entity.Users;
import cn.training.ticketing.common.vo.LoginVO;
import cn.training.ticketing.common.vo.RegisterVO;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import cn.training.ticketing.common.exception.BusinessException.Kind;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 登录注册的业务层实现。
 * <p>
 * 注册流程：规范化用户名并校验密码长度 → 查询用户名是否重复 → 用 BCrypt 加密密码
 * → 写入默认角色为 BUYER 的用户。登录流程：查询用户并校验 BCrypt 密码 → 检查账号状态
 * → 由 Sa-Token 签发登录令牌 → 把账号版本保存到 Redis 令牌会话。控制层不直接访问数据库，持久化操作均委托给 Mapper。
 * </p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    /** 用户表持久化接口，负责按用户名查询和新增用户。 */
    private final AuthUserMapper authUserMapper;
    /** 密码编码器：注册时生成 BCrypt 哈希，登录时比较明文密码和哈希。 */
    private final PasswordEncoder passwordEncoder;

    /**
     * 注册普通购票用户。
     *
     * @param dto 注册请求参数，字段格式已由控制层的 @Valid 初步校验
     * @return 不含密码信息的注册结果
     */
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public RegisterVO register(RegisterDTO dto) {
        // 用户名用于查重，明文密码只交给密码编码器。
        String username = dto.getUsername();
        String password = dto.getPassword();
        // 先查询一次用于返回明确的“用户名已存在”提示。
        if (authUserMapper.queryByUsername(username) != null) {
            log.error("用户名已存在");
            throw new BusinessException(Kind.CONFLICT, "用户名已存在");
        }

        Users user = new Users();
        // 用户 ID 由服务端生成，避免客户端伪造或枚举。
        user.setId(UUID.randomUUID().toString());
        BeanUtils.copyProperties(dto, user, "password");
        // 只保存不可逆的 BCrypt 哈希，数据库和响应中都不会出现明文密码。
        user.setPasswordHash(passwordEncoder.encode(password));
        // 数据库中使用整数 1 表示账号启用。
        user.setEnabled(1);
        user.setCreatedAt(LocalDateTime.now());
        try {
            authUserMapper.insert(user);
            // 注册和分配默认角色共用事务。角色不存在或已停用时，回滚刚插入的用户。
            if (authUserMapper.assignBuyer(user.getId()) != 1)
                throw new BusinessException(Kind.CONFLICT, "默认角色不可用");
        } catch (DuplicateKeyException ex) {
            // 并发注册同一用户名时，先查后插仍可能撞上唯一索引，这里转换成同样的业务错误。
            throw new BusinessException(Kind.CONFLICT, "用户名已存在");
        }
        // 只返回 id、username、roles，明确排除 passwordHash。
        return new RegisterVO(user.getId(), user.getUsername(), java.util.List.of(UserRole.BUYER.name()));
    }

    /**
     * 校验登录凭据，由 Sa-Token 签发登录令牌，每个令牌绑定独立的登录版本。
     *
     * @param dto 登录请求参数，字段格式已由控制层的 @Valid 初步校验
     * @return 登录令牌、用户名、角色和过期时间戳
     */
    @Override
    public LoginVO login(LoginDTO dto) {
        String username = dto.getUsername();
        String password = dto.getPassword();
        Users user = authUserMapper.queryByUsername(username);

        // 用户不存在、密码超过 BCrypt 上限或密码不匹配，都返回相同的提示，不暴露具体失败原因。
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            log.error("用户名或密码错误");
            throw new BusinessException(Kind.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!Integer.valueOf(1).equals(user.getEnabled())) {
            log.error("账号已禁用");
            throw new BusinessException(Kind.UNAUTHORIZED, "账号已禁用");
        }

        // 登录响应中的角色和权限供页面初始化。后续请求由网关重新核对当前授权。
        var roles = authUserMapper.roles(user.getId());
        var permissions = authUserMapper.permissions(user.getId());
        // 每次登录签发独立令牌，避免新登录覆盖旧令牌绑定的版本号。
        StpUtil.login(user.getId(), new cn.dev33.satoken.stp.parameter.SaLoginParameter().setIsShare(false));
        // 重置密码或启停账号会递增数据库版本，旧令牌即使尚未过期也无法再访问业务接口。
        StpUtil.getTokenSession().set(AuthConstants.SESSION_VERSION, String.valueOf(user.getSessionVersion()));
        String token = StpUtil.getTokenValue();
        // 返回首次到期时间供旧客户端参考，续期后的有效性由服务器判断。
        long expiresAt = System.currentTimeMillis() + StpUtil.getTokenTimeout() * 1000L;
        log.info("用户 {} 登录成功", user.getId());
        return new LoginVO(token, user.getUsername(), roles, permissions, expiresAt);
    }
}
