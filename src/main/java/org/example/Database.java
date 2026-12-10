package org.example;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class Database {
    public static void main(String[] args) {
        Connection conn = null;
        try {
            conn = DriverManager.getConnection("jdbc:sqlite:job.db");
            Statement st = conn.createStatement();
            st.execute("""
                    create table if not exists jd_analysis (
                        id integer primary key autoincrement,
                        company text,
                        title text,
                        raw_text text not null,
                        keywords text,
                        requirements text,
                        preferences text,
                        created_at text not null
                    )
                    """);
            st.execute("""
                    create table if not exists resume_match (
                                                    id          integer primary key autoincrement,
                                                    resume_text text not null,
                                                    jd_text     text not null,
                                                    score       integer,
                                                    matched     text,
                                                    missing     text,
                                                    advice      text,
                                                    created_at  text not null
                    )
                    """);
            System.out.println("建表成功");
        }catch (SQLException e){
            System.out.println("出错了：" + e.getMessage());
        }finally {
            if (conn!=null){
                try {
                    conn.close();
                }catch (SQLException e){
                    System.out.println("出错了：" + e.getMessage());
                }

            }
        }
    }
}
