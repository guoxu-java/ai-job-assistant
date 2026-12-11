package org.example;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.example.JsonUtil;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/jd")
public class JdController {
    private final ChatClient ai;
    private final RedisService redis;
    public JdController(@Value("${ai.api-key}") String apiKey,
                        @Value("${ai.url}") String url,
                        @Value("${ai.model}") String model,
                        RedisService redis) {
        this.ai = new ChatClient(apiKey, url, model);
        this.redis = redis;
    }
    @PostMapping("/analyze")
    public Map<String,String> analyze(@RequestBody Map<String,String> body){
        String now = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String jdText = body.get("jdText");
        String cacheKey = "jd:analysis:" + Math.abs(jdText.hashCode());
        String cached = redis.get(cacheKey);
        if (cached != null) {
            ObjectMapper m = new ObjectMapper();
            Map<String, String> hit = null;
            try {
                hit = m.readValue(cached, Map.class);
            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
            hit.put("fromCache", "true");
            return hit;
        }
        String raw = ai.chat(buildPrompt(jdText));
        ObjectMapper mapper = new ObjectMapper();
        Map<String,String> result = new HashMap<>();
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:job.db")) {
            String clean =JsonUtil.extractJson(raw);
            if (clean == null) {
                result.put("error", "AI 返回里找不到 JSON 片段");
                return result;
            }
            JsonNode node = mapper.readTree(clean);
            String company = node.path("company").asText();
            String title = node.path("title").asText();
            String keywords = node.path("keywords").toString();
            String requirements = node.path("requirements").toString();
            String preferences = node.path("preferences").toString();
            String raw_text = jdText;
            String created_at = now;
            String sql = "insert into jd_analysis(company, title, raw_text, keywords, requirements, preferences, created_at)" +
                    "values(?, ?, ?, ?, ?, ?, ?)";
            PreparedStatement ps = conn.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
            ps.setString(1,company);
            ps.setString(2,title);
            ps.setString(3,raw_text);
            ps.setString(4,keywords);
            ps.setString(5,requirements);
            ps.setString(6,preferences);
            ps.setString(7,created_at);
            ps.executeUpdate();
            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()){
                long nextId =keys.getLong(1);
                String id = String.valueOf(nextId);
                result.put("id",id);
            }


            result.put("company",company);
            result.put("title",title);
            result.put("raw_text",raw_text);
            result.put("keywords",keywords);
            result.put("requirements",requirements);
            result.put("preferences",preferences);
            result.put("created_at",created_at);
            redis.set(cacheKey, mapper.writeValueAsString(result), 3600);
            return result;
        } catch (JsonProcessingException e) {
            result.put("error", "AI 返回的不是合法 JSON：" + e.getMessage());
            return result;
        } catch (SQLException e){
            result.put("error", "数据库出错：" + e.getMessage());
            return result;
        }

    }
    private String buildPrompt(String jdText) {
        return """
                你是一个 JD 分析助手。请分析下面的岗位描述，只输出 JSON，不要任何解释，不要 markdown 代码块。
                格式严格如下：
                {"company":"公司名，没有就空字符串","title":"岗位名","keywords":["关键词1","关键词2"],"requirements":["硬性要求1"],"preferences":["隐性偏好1"]}

                岗位描述：
                """ + jdText;
    }
    @GetMapping("/list")
    public List<Map<String,String>> list(){
        List<Map<String,String>> result = new ArrayList<>();

        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:job.db")) {
            String sql = "select id, company, title, created_at from jd_analysis order by id desc";
            PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery();
            while (rs.next()){
                Map<String,String> map = new HashMap<>();
                map.put("id",rs.getString("id"));
                map.put("company",rs.getString("company"));
                map.put("created_at",rs.getString("created_at"));
                map.put("title",rs.getString("title"));
                result.add(map);
            }
        } catch (SQLException e) {
            System.out.println("error,数据库出错：" + e.getMessage());
            return result;
        }
        return result;
    }

    @GetMapping("/boom")
    public String boom() {
        throw new RuntimeException("我故意炸的");
    }
}
