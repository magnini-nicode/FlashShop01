package cn.wolfcode.mapper;

import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.domain.LoginLog;
import cn.wolfcode.domain.UserLogin;
/*在你的 Service 层，执行完 mapper.insertLoginLong(log) 之后，你会惊喜地发现 log.getId() 居然有值了！*/
public interface UserMapper {
    UserLogin selectUserLoginByPhone(Long phone);
    UserInfo selectUserInfoPhone(Long phone);
    int insertLoginLong(LoginLog loginLog);
}
