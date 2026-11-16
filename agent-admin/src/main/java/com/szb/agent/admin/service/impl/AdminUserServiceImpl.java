package com.szb.agent.admin.service.impl;

import cn.hutool.core.util.StrUtil;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.domain.AdminUser;
import com.szb.agent.admin.mapper.AdminUserMapper;
import com.szb.agent.admin.service.AdminUserService;
import com.szb.agent.admin.controller.admin.vo.UserPageReqVO;
import com.szb.agent.admin.controller.admin.vo.UserSaveReqVO;
import jakarta.annotation.Resource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception0;

/**
 * 后台用户 Service 实现类
 */
@Service
public class AdminUserServiceImpl implements AdminUserService {

    @Resource
    private AdminUserMapper adminUserMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public Long createUser(UserSaveReqVO createReqVO) {
        //  根据用户名在数据库中检索用户，用于唯一性校验
        AdminUser existingUser = adminUserMapper.selectOne(AdminUser::getUsername, createReqVO.getUsername());
        //  如果检索出的用户不为空，说明用户名已存在
        if (existingUser != null) {
            //  抛出用户名已存在的业务异常
            throw exception0(400, "用户名已存在");
        }

        //  使用 Bean 拷贝工具将 VO 转换成 AdminUser 实体对象
        AdminUser user = BeanUtils.toBean(createReqVO, AdminUser.class);
        //  检查请求参数中的密码是否非空
        if (StrUtil.isNotEmpty(createReqVO.getPassword())) {
            //  对原始密码进行 BCrypt 加密处理并设置回实体中
            user.setPassword(passwordEncoder.encode(createReqVO.getPassword()));
        }
        //  设置创建时间为当前时间
        user.setCreateTime(LocalDateTime.now());
        //  将用户实体记录插入到数据库中
        adminUserMapper.insert(user);
        //  返回数据库自动生成并设置的主键 ID
        return user.getId();
    }

    @Override
    public void updateUser(UserSaveReqVO updateReqVO) {
        //  根据 ID 从数据库中检索出要修改的用户
        AdminUser user = adminUserMapper.selectById(updateReqVO.getId());
        //  如果查询结果为空，说明该用户不存在
        if (user == null) {
            //  抛出用户不存在的业务异常
            throw exception0(404, "用户不存在");
        }

        //  判断要修改的用户名是否非空，若非空则需要做唯一性校验
        if (StrUtil.isNotEmpty(updateReqVO.getUsername())) {
            //  根据修改后的用户名在数据库中检索用户
            AdminUser existingUser = adminUserMapper.selectOne(AdminUser::getUsername, updateReqVO.getUsername());
            //  如果存在同名用户，且该同名用户不是当前被修改的用户自身
            if (existingUser != null && !existingUser.getId().equals(updateReqVO.getId())) {
                //  抛出用户名已存在的业务异常
                throw exception0(400, "用户名已存在");
            }
        }

        //  将保存请求的 VO 数据转换为更新专用的实体对象
        AdminUser updateObj = BeanUtils.toBean(updateReqVO, AdminUser.class);
        //  检查参数中是否传入了新密码
        if (StrUtil.isNotEmpty(updateReqVO.getPassword())) {
            //  如果传入了新密码，则对其进行 BCrypt 加密处理
            updateObj.setPassword(passwordEncoder.encode(updateReqVO.getPassword()));
        } else {
            //  如果未传入新密码，则将实体中的密码字段置为空，避免 MyBatis 更新时覆盖原密码
            updateObj.setPassword(null);
        }
        
        //  根据主键 ID 将实体中非空的字段更新到数据库中
        adminUserMapper.updateById(updateObj);
    }

    @Override
    public void deleteUser(Long id) {
        //  根据 ID 从数据库中查询用户记录
        AdminUser user = adminUserMapper.selectById(id);
        //  如果用户不存在，则无法执行删除操作
        if (user == null) {
            //  抛出用户不存在的业务异常
            throw exception0(404, "用户不存在");
        }
        //  根据主键 ID 从数据库中删除该用户
        adminUserMapper.deleteById(id);
    }

    @Override
    public AdminUser getUser(Long id) {
        //  根据主键 ID 从数据库中直接查询并返回用户实体对象
        return adminUserMapper.selectById(id);
    }

    @Override
    public PageResult<AdminUser> getUserPage(UserPageReqVO pageReqVO) {
        //  根据分页请求参数中的页码、大小和过滤条件，进行分页查询并返回结果
        return adminUserMapper.selectPage(pageReqVO);
    }

    @Override
    public AdminUser login(String username, String password) {
        //  根据输入的用户名查询对应的用户记录
        AdminUser user = adminUserMapper.selectOne(AdminUser::getUsername, username);

        //  如果根据用户名没查到对应用户
        if (user == null) {
            //  抛出账号或密码错误的业务异常（避免向用户暴露账号是否存在）
            throw exception0(400, "账号或密码错误");
        }

        //  校验输入的密码是否与数据库中加密存储的密码一致
        if (!passwordEncoder.matches(password, user.getPassword())) {
            //  如果不一致，则抛出账号或密码错误的业务异常
            throw exception0(400, "账号或密码错误");
        }

        //  检查用户状态是否已被停用（状态不为空且不等于 0 表示停用）
        if (user.getStatus() != null && user.getStatus() != 0) {
            //  抛出账号已被停用的业务异常
            throw exception0(400, "账号已被停用");
        }

        //  返回登录校验通过的用户对象
        return user;
    }

    public static void main(String[] args) {
        //  创建密码加密器实例
        BCryptPasswordEncoder bCryptPasswordEncoder = new BCryptPasswordEncoder();
        //  对默认密码 'your-password' 进行加密
        String encode = bCryptPasswordEncoder.encode("your-password");
        //  输出加密后的哈希值到控制台
        System.out.println(encode);
    }
}
