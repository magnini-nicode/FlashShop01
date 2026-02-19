package cn.wolfcode.web.controller;

import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.UserLogin;
import cn.wolfcode.domain.UserResponse;
import cn.wolfcode.service.IUserService;
import cn.wolfcode.util.MD5Util;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.io.RandomAccessFile;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/token")
public class TokenController {
    @Autowired
    private IUserService userService;

    @RequestMapping("/initData")
    @Transactional
    public Result<String> initData() throws Exception{
        List<UserLogin> userLoginList = initUserLogin(500);
        createToken(userLoginList);
        return Result.success("");
    }

    private List<UserLogin> initUserLogin(int count) throws Exception{
        List<UserLogin> userLoginList = new ArrayList<>();
        List<UserInfo> userInfoList = new ArrayList<>();
        for(int i = 0; i < count; i++){
            UserLogin userLogin = new UserLogin();
            userLogin.setPhone(13000000000L+i);
            userLogin.setPassword("123456");
            userLogin.setSalt("123456");
            userLoginList.add(userLogin);

            UserInfo userInfo = new UserInfo();
            userInfo.setNickName("测试账号"+i);
            userInfo.setPhone(userLogin.getPhone());
            userInfo.setBirthDay("1990-01-01");
            userInfo.setHead("1.jpg");
            userInfo.setInfo("");
            userInfoList.add(userInfo);
        }
        insertUserLoginToDb(userLoginList);
        insertUserInfoToDb(userInfoList);
        return userLoginList;
    }

    private void insertUserLoginToDb(List<UserLogin> userLoginList) throws Exception{
        Connection conn = getConn();
        String sql = "insert into t_user_login(phone,password,salt) values(?,?,?)";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        for(int i = 0; i < userLoginList.size(); i++){
            UserLogin userLogin = userLoginList.get(i);
            pstmt.setLong(1,userLogin.getPhone());
            pstmt.setString(2, MD5Util.encode(userLogin.getPassword(),userLogin.getSalt()));
            pstmt.setString(3,userLogin.getSalt());
            pstmt.addBatch();
        }
        pstmt.executeBatch();
        pstmt.close();
        conn.close();
    }

    private void insertUserInfoToDb(List<UserInfo> userInfoList) throws Exception{
        Connection conn = getConn();
        String sql = "insert into t_user_info(phone,nickname,head,birthDay,info)values(?,?,?,?,?)";
        PreparedStatement pstmt = conn.prepareStatement(sql);
        for(int i = 0; i < userInfoList.size(); i++){
            UserInfo userInfo = userInfoList.get(i);
            pstmt.setLong(1, userInfo.getPhone());
            pstmt.setString(2, userInfo.getNickName());
            pstmt.setString(3, userInfo.getHead());
            pstmt.setString(4, userInfo.getBirthDay());
            pstmt.setString(5, userInfo.getInfo());
            pstmt.addBatch();
        }
        pstmt.executeBatch();
        pstmt.close();
        conn.close();
    }

    private void createToken(List<UserLogin> userLoginList) throws Exception{
        File file = new File("D:/token.txt");
        if(file.exists()){
            boolean ret = file.delete();
            System.out.println("源文件是否存在："+ret);
        }
        RandomAccessFile raf = new RandomAccessFile(file, "rw");
        boolean newFile = file.createNewFile();
        System.out.println("创建新的 tokens.txt 文件：" + newFile);
        raf.seek(0);
        for(int i = 0; i < userLoginList.size(); i++){
            UserLogin userLogin = userLoginList.get(i);
            UserResponse login = userService.login(userLogin.getPhone(), userLogin.getPassword(),"0:0:0:0:0:0:0:1",null);
            String row = login.getToken();
            raf.seek(raf.length());
            raf.write(row.getBytes());
            raf.write("\r\n".getBytes());
        }
        raf.close();
    }

    public static Connection getConn() throws Exception{
       String url = "jdbc:mysql://127.0.0.1:3306/shop-uaa?serverTimezone=GMT%2B8&useUnicode=true&characterEncoding=UTF-8";
       String username = "root";
       String password = "wjqmswcs318";
       String driver = "com.mysql.jdbc.Driver";
       Class.forName(driver);
       /*1. import 的本质：编译时的“契约”
如果你写了 import com.mysql.jdbc.Driver;：

逻辑后果：你的 Java 源代码在编译成 .class 文件时，编译器会强行检查你的电脑里有没有这个 Jar 包。如果没有，编译直接报错。

死绑定：这意味着你的程序“还没跑起来”就已经和 MySQL 绑定了。如果你想换成 Oracle，你必须修改源代码，重新编译。

2. Class.forName 的本质：运行时的“动态召唤”
如果你用字符串代替 import：

编译期：编译器只看到一个普通的字符串 "com.mysql..."。它并不关心这个类到底在不在，所以编译能直接通过。

运行期：当程序真的跑到了这一行，JVM 才会根据字符串去翻箱倒柜找这个类。

解耦逻辑：你可以把这个字符串写在外部的 config.properties 文件里。

今天文件里写 mysql，程序就加载 MySQL 驱动。

明天文件里改 oracle，程序就加载 Oracle 驱动。

整个过程中，你不需要重新编译任何 Java 代码。*/
        return DriverManager.getConnection(url, username, password);
    }
}
