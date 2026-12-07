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
                        .title("National College English Speech Contest (Campus Round)")
                        .category("Speech")
                        .organizer("AmiLingo Academic Center")
                        .location("Online preliminary + on-site final")
                        .contestDate(today.plusDays(30))
                        .registrationDeadline(today.plusDays(12))
                        .capacity(120)
                        .contact("contest@amilingo.example")
                        .description("An English speech contest open to all students, themed \"Language and the Future\". "
                                + "Submit a 3-minute speech video for the preliminary round; finalists compete on site. "
                                + "Outstanding speakers receive certificates and scholarship recommendations.")
                        .createdBy(0L)
                        .build(),
                Competition.builder()
                        .title("Multilingual Translation Challenge")
                        .category("Translation")
                        .organizer("School of Foreign Languages")
                        .location("Building B203")
                        .contestDate(today.plusDays(45))
                        .registrationDeadline(today.plusDays(20))
                        .capacity(60)
                        .contact("translation@amilingo.example")
                        .description("A Chinese-English-Japanese-Korean translation challenge covering literary, business, "
                                + "and technical texts. This is an individual event: translate under time pressure on site, "
                                + "judged on accuracy, fluency, and style.")
                        .createdBy(0L)
                        .build(),
                Competition.builder()
                        .title("Campus Writing Marathon")
                        .category("Writing")
                        .organizer("AmiLingo Writing Studio")
                        .location("Library Makerspace")
                        .contestDate(today.plusDays(60))
                        .registrationDeadline(today.plusDays(35))
                        .capacity(40)
                        .contact("writing@amilingo.example")
                        .description("A 6-hour writing challenge. Choose short fiction, personal essays, or criticism. "
                                + "On-site coaching and refreshments are provided. Finishers receive an e-certificate, "
                                + "and the top three works are included in the campus anthology.")
                        .createdBy(0L)
                        .build()
        );
        competitionRepository.saveAll(seeds);
        log.info("Contest seed completed: {} competition(s) created", seeds.size());
    }
}