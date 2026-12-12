package server.persistence;

import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import server.persistence.mapper.LikeMapper;
import server.persistence.mapper.ProjectDetailMapper;
import server.persistence.mapper.ReviewMapper;
import server.persistence.mapper.SupportMapper;

import java.io.IOException;
import java.io.Reader;


public class MyBatisConnectionFactory {

    private static final Class<?>[] MAPPERS = {
            SupportMapper.class,
            ReviewMapper.class,
            LikeMapper.class,
            ProjectDetailMapper.class
    };

    private static final SqlSessionFactory sqlSessionFactory;

    static {
        String resource = "config/mybatis-config.xml";
        try (Reader reader = Resources.getResourceAsReader(resource)) {
            sqlSessionFactory = new SqlSessionFactoryBuilder().build(reader, "development");

            Configuration configuration = sqlSessionFactory.getConfiguration();
            for (Class<?> mapper : MAPPERS) {
                if (!configuration.hasMapper(mapper)) {
                    configuration.addMapper(mapper);
                }
            }
        } catch (IOException e) {
            // 설정 파일을 못 읽으면 null 팩토리로 진행하지 않고 즉시 실패시킨다
            throw new ExceptionInInitializerError("MyBatis 설정 로드 실패: " + resource + " - " + e.getMessage());
        }
    }

    public static SqlSessionFactory getSqlSessionFactory() {
        return sqlSessionFactory;
    }
}
