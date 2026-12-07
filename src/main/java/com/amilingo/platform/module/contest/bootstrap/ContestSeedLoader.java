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
                        .article("""
                                Dear students and colleagues,

                                It is our great pleasure to announce the National College English Speech Contest
                                (Campus Round), an occasion that celebrates confidence, clarity, and the art of
                                thoughtful expression. We warmly invite every student who wishes to share a voice
                                and a vision to join us on this inspiring journey.

                                Theme and Format
                                This year's theme, "Language and the Future", invites participants to reflect on how
                                language shapes the way we learn, work, and connect. Contestants will submit a
                                three-minute speech video for the preliminary round. Finalists will then speak on
                                stage before a panel of distinguished judges and an enthusiastic campus audience.

                                Schedule
                                Please note that the registration deadline is twelve days from the announcement of
                                this notice, and the final round will take place thirty days from today. We kindly
                                encourage early registration so that our team can prepare the necessary materials
                                and arrange a smooth experience for every participant.

                                Registration
                                The event is open to all students, with a capacity of 120 participants. To secure a
                                place, please complete the online registration before the deadline. Should the event
                                reach full capacity, we will maintain a waiting notice and update the contest board
                                accordingly.

                                Contact
                                For any questions regarding the contest, please contact contest@amilingo.example.
                                Our staff will be delighted to assist you with registration, technical matters, and
                                any other enquiries.

                                Closing
                                We look forward to welcoming you, hearing your stories, and celebrating the remarkable
                                talent that makes our campus community so vibrant. With sincere thanks and warm
                                regards, the AmiLingo Academic Center.
                                """)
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
                        .article("""
                                Dear language enthusiasts,

                                The School of Foreign Languages is delighted to present the Multilingual
                                Translation Challenge, a celebration of precision, cultural understanding, and the
                                beauty of communication across languages. We cordially invite you to take part in
                                this stimulating event.

                                Theme and Format
                                Participants will translate texts across Chinese, English, Japanese, and Korean,
                                covering literary, business, and technical materials. This is an individual event.
                                Contestants will complete their translations on site under a limited time, after
                                which a panel of judges will evaluate the work on accuracy, fluency, and style.

                                Schedule
                                The registration deadline is twenty days from the announcement of this notice, and
                                the challenge will be held forty-five days from today in Building B203. We recommend
                                that participants arrive early to settle in and review the guidelines.

                                Registration
                                The challenge welcomes up to 60 participants. Places will be confirmed on a
                                first-come, first-served basis, so we encourage you to register at your earliest
                                convenience. Detailed instructions will be shared with registered participants
                                before the event.

                                Contact
                                Should you have any questions, please reach out to
                                translation@amilingo.example. Our team is happy to provide guidance on the format,
                                the venue, and any accessibility needs.

                                Closing
                                We sincerely hope you will join us for this rewarding occasion and look forward to
                                witnessing the elegance and insight of your work. With warm regards, the School of
                                Foreign Languages.
                                """)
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
                        .article("""
                                Dear writers and storytellers,

                                It is with genuine pleasure that the AmiLingo Writing Studio announces the Campus
                                Writing Marathon, a day devoted to imagination, discipline, and the quiet joy of
                                putting words on paper. We warmly invite you to set aside a few hours for your
                                craft and to share in a welcoming community of writers.

                                Theme and Format
                                Participants may choose short fiction, personal essays, or criticism. The marathon
                                runs for six hours, during which writers are encouraged to develop a complete piece
                                at their own pace. On-site coaching and refreshments will be provided throughout
                                the day to support your creative process.

                                Schedule
                                The registration deadline is thirty-five days from the announcement of this notice,
                                and the marathon will take place sixty days from today in the Library Makerspace.
                                Please plan to arrive a little early so that we may begin promptly.

                                Registration
                                The event is limited to 40 participants. We kindly ask interested students to
                                register before the deadline to secure a place. All finishers will receive an
                                electronic certificate, and the top three works will be included in the campus
                                anthology.

                                Contact
                                For further information, please contact writing@amilingo.example. Our team will be
                                pleased to answer your questions about the format, the venue, and the anthology.

                                Closing
                                We look forward to writing alongside you and to celebrating the many voices that
                                enrich our campus. With sincere appreciation, the AmiLingo Writing Studio.
                                """)
                        .createdBy(0L)
                        .build()
        );
        competitionRepository.saveAll(seeds);
        log.info("Contest seed completed: {} competition(s) created", seeds.size());
    }
}