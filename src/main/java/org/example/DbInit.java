package org.example;

import org.springframework.boot.CommandLineRunner;      // Spring 启动完会自动执行 run()
import org.springframework.stereotype.Component;         // 交给 Spring 管理
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

@Component                                              // 声明为组件，Spring 会自动调用它的 run()
public class DbInit implements CommandLineRunner {

    @Override
    public void run(String... args) {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:job.db");
             Statement st = conn.createStatement()) {

            // ① 建 jd_analysis 表（把 Database.java 里那段搬过来）
            st.execute("""
                    create table if not exists jd_analysis (
                        id integer primary key autoincrement,
                        company text, title text, raw_text text not null,
                        keywords text, requirements text, preferences text,
                        created_at text not null
                    )
                    """);

            // ② 建 resume_match 表
            st.execute("""
                    create table if not exists resume_match (
                        id integer primary key autoincrement,
                        resume_text text not null, jd_text text not null,
                        score integer, matched text, missing text,
                        advice text, created_at text not null
                    )
                    """);

            System.out.println("[DbInit] 建表完成");

        } catch (Exception e) {
            System.out.println("[DbInit] 建表失败：" + e.getMessage());
        }
    }
}