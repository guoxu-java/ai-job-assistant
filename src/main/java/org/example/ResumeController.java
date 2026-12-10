package org.example;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@RequestMapping("/api/resume")
@RestController
public class ResumeController {
    private final ChatClient ai;
    public ResumeController(@Value("${ai.api-key}") String apiKey,
                        @Value("${ai.url}") String url,
                        @Value("${ai.model}") String model) {
        this.ai = new ChatClient(apiKey,url,model);
    }
    @PostMapping("/match")     // ② 贴在接口方法上
    public Map<String, String> match(@RequestBody Map<String, String> body) {
        String resumeText = body.get("resumeText");
        String jdText = body.get("jdText");
        Map<String,String> result = new HashMap<>();
        String raw = ai.chat(buildMatchPrompt(resumeText, jdText));
        String clean =JsonUtil.extractJson(raw);
        if (clean == null) {
            result.put("error", "AI 返回里找不到 JSON 片段");
            return result;
        }
        ObjectMapper mapper = new ObjectMapper();
        try {
            JsonNode node = mapper.readTree(clean);
            String score   = node.path("score").asText();
            String matched = node.path("matched").toString();
            String missing = node.path("missing").toString();
            String advice  = node.path("advice").toString();

            result.put("score", score);
            result.put("matched", matched);
            result.put("missing", missing);
            result.put("advice", advice);
            try (Connection conn = DriverManager.getConnection("jdbc:sqlite:job.db")) {
                String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                String sql = "insert into resume_match(resume_text, jd_text, score, matched, missing, advice, created_at) values(?,?,?,?,?,?,?)";
                PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                ps.setInt(3,Integer.parseInt(score));
                ps.setString(1,resumeText);
                ps.setString(2,jdText);
                ps.setString(4,matched);
                ps.setString(5,missing);
                ps.setString(6,advice);
                ps.setString(7,now);
                ps.executeUpdate();
                ResultSet keys = ps.getGeneratedKeys();
                if (keys.next()){
                    long newId = keys.getLong(1);
                    result.put("id",String.valueOf(newId));
                }
            } catch (SQLException e) {
                result.put("error", "入库失败：" + e.getMessage());
                return result;
            }
            return result;
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

    }
    private String buildMatchPrompt(String resumeText, String jdText) {
        return """
            你是一个简历匹配分析师。请对比下面的【简历】和【岗位描述】，只输出 JSON，不要任何解释，不要 markdown 代码块。
            格式严格如下：
            {"score":0到100的整数,"matched":["简历中符合要求的点"],"missing":["简历中缺失或不足的要求"],"advice":["具体的改进建议，每条一句话"]}

            【岗位描述】
            """ + jdText + """

            【简历】
            """ + resumeText;
    }
}
