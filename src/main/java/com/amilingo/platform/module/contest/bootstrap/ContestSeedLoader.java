package com.amilingo.platform.module.contest.bootstrap;

import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** 竞赛区示例数据：表为空时插入几场可报名的比赛，便于本地演示。 */
@Component
@ConditionalOnProperty(name = "contest.seed.enabled", havingValue = "true", matchIfMissing = true)
public class ContestSeedLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ContestSeedLoader.class);

    private final CompetitionRepository competitionRepository;

    public ContestSeedLoader(CompetitionRepository competitionRepository) {
        this.competitionRepository = competitionRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (competitionRepository.count() > 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        List<Competition> seeds = List.of(
                Competition.builder()
                        .title("全国大学生英语演讲大赛（校赛）")
                        .category("演讲")
                        .organizer("AmiLingo 学术中心")
                        .location("线上初赛 + 线下决赛")
                        .contestDate(today.plusDays(30))
                        .registrationDeadline(today.plusDays(12))
                        .capacity(120)
                        .contact("contest@amilingo.example")
                        .description("面向全校学生的英语演讲比赛，主题为「语言与未来」。初赛提交 3 分钟演讲视频，"
                                + "入围者参加线下决赛。优秀选手将获得证书与奖学金推荐资格。")
                        .createdBy(0L)
                        .build(),
                Competition.builder()
                        .title("多语种翻译挑战赛")
                        .category("翻译")
                        .organizer("外国语学院")
                        .location("教学楼 B203")
                        .contestDate(today.plusDays(45))
                        .registrationDeadline(today.plusDays(20))
                        .capacity(60)
                        .contact("translation@amilingo.example")
                        .description("中英日韩四语种互译挑战，涵盖文学、商务与科技三类文本。比赛为个人赛，"
                                + "现场限时完成翻译任务，评委从准确性、流畅度与文采三个维度评分。")
                        .createdBy(0L)
                        .build(),
                Competition.builder()
                        .title("校园写作马拉松")
                        .category("写作")
                        .organizer("AmiLingo 写作工坊")
                        .location("图书馆创客空间")
                        .contestDate(today.plusDays(60))
                        .registrationDeadline(today.plusDays(35))
                        .capacity(40)
                        .contact("writing@amilingo.example")
                        .description("连续 6 小时的写作挑战，任选短篇小说、散文或评论写作。现场提供写作指导与茶歇，"
                                + "完赛者可获得电子证书，前三名作品将收录进校园文集。")
                        .createdBy(0L)
                        .build()
        );
        competitionRepository.saveAll(seeds);
        log.info("Contest seed completed: {} competition(s) created", seeds.size());
    }
}