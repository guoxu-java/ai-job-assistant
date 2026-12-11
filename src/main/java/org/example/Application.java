package org.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

@SpringBootApplication
public class Application {

    public static void main(String[] args) throws Exception {
        initDatabase();                                    // ① 先建表（在 Spring 启动之前）
        SpringApplication.run(Application.class, args);
    }

    static void initDatabase() throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:job.db");
             Statement st = conn.createStatement()) {

            st.execute("""
                    create table if not exists jd_analysis (
                        id integer primary key autoincrement,
                        company text, title text, raw_text text not null,
                        keywords text, requirements text, preferences text,
                        created_at text not null
                    )
                    """);

            st.execute("""
                    create table if not exists resume_match (
                        id integer primary key autoincrement,
                        resume_text text not null, jd_text text not null,
                        score integer, matched text, missing text,
                        advice text, created_at text not null
                    )
                    """);

            System.out.println("[Init] 数据库初始化完成");        // ② 这行一定会出现在日志开头
        }
    }
}