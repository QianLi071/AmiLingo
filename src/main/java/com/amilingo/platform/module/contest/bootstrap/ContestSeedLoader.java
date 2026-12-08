package com.amilingo.platform.module.contest.bootstrap;

import com.amilingo.platform.module.contest.entity.Competition;
import com.amilingo.platform.module.contest.entity.ContestNotification;
import com.amilingo.platform.module.contest.entity.ContestRegistration;
import com.amilingo.platform.module.contest.entity.ContestSubmission;
import com.amilingo.platform.module.contest.entity.ExamEvent;
import com.amilingo.platform.module.contest.entity.SeatSubscription;
import com.amilingo.platform.module.contest.enums.RegistrationMode;
import com.amilingo.platform.module.contest.enums.RegistrationStatus;
import com.amilingo.platform.module.contest.enums.SubmissionStatus;
import com.amilingo.platform.module.contest.repository.CompetitionRepository;
import com.amilingo.platform.module.contest.repository.ContestNotificationRepository;
import com.amilingo.platform.module.contest.repository.ContestRegistrationRepository;
import com.amilingo.platform.module.contest.repository.ContestSubmissionRepository;
import com.amilingo.platform.module.contest.repository.ExamEventRepository;
import com.amilingo.platform.module.contest.repository.SeatSubscriptionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 竞赛区示例数据：表为空时插入比赛、考位、报名与通知，便于本地演示。 */
@Component
@ConditionalOnProperty(name = "contest.seed.enabled", havingValue = "true", matchIfMissing = true)
public class ContestSeedLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ContestSeedLoader.class);

    /** dev profile 下无认证时的默认用户。 */
    private static final Long DEMO_USER_ID = 1L;

    private final CompetitionRepository competitionRepository;
    private final ExamEventRepository examEventRepository;
    private final ContestRegistrationRepository registrationRepository;
    private final ContestSubmissionRepository submissionRepository;
    private final ContestNotificationRepository notificationRepository;
    private final SeatSubscriptionRepository seatSubscriptionRepository;

    public ContestSeedLoader(CompetitionRepository competitionRepository,
                             ExamEventRepository examEventRepository,
                             ContestRegistrationRepository registrationRepository,
                             ContestSubmissionRepository submissionRepository,
                             ContestNotificationRepository notificationRepository,
                             SeatSubscriptionRepository seatSubscriptionRepository) {
        this.competitionRepository = competitionRepository;
        this.examEventRepository = examEventRepository;
        this.registrationRepository = registrationRepository;
        this.submissionRepository = submissionRepository;
        this.notificationRepository = notificationRepository;
        this.seatSubscriptionRepository = seatSubscriptionRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Competition> competitions = ensureCompetitions();
        List<ExamEvent> events = ensureExamEvents();
        seedRegistrations(competitions);
        seedSubmissions(competitions);
        seedNotifications(competitions);
        seedSeatSubscriptions(events);
    }

    private List<Competition> ensureCompetitions() {
        if (competitionRepository.count() > 0) {
            return competitionRepository.findAllByOrderByCreatedAtDesc();
        }
        LocalDate today = LocalDate.now();
        List<Competition> seeds = new ArrayList<>();
        seeds.addAll(List.of(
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
        ));
        seeds.addAll(buildExtraCompetitions(today));
        competitionRepository.saveAll(seeds);
        log.info("Contest seed completed: {} competition(s) created", seeds.size());
        return seeds;
    }

    /** 补充 6 场不同类型的比赛，让列表、日历和筛选项都有足够数据。 */
    private List<Competition> buildExtraCompetitions(LocalDate today) {
        return List.of(
                Competition.builder()
                        .title("Campus Debate Championship")
                        .category("Debate")
                        .organizer("Student Debate Society")
                        .location("Student Center Hall")
                        .contestDate(today.plusDays(25))
                        .registrationDeadline(today.plusDays(8))
                        .cancellationDeadline(today.plusDays(6))
                        .submissionDeadline(today.plusDays(23))
                        .capacity(64)
                        .requiresApproval(false)
                        .registrationMode(RegistrationMode.INDIVIDUAL)
                        .resultsPublished(false)
                        .blindReview(true)
                        .judgeDeadline(today.plusDays(27))
                        .contact("debate@amilingo.example")
                        .description("A British Parliamentary style debate tournament for individual speakers. "
                                + "Preliminary rounds run online, and the top sixteen speakers advance to the on-site final.")
                        .article("""
                                Dear debaters,

                                The Student Debate Society invites you to the Campus Debate Championship, a
                                weekend of argument, wit, and respectful disagreement. Whether you are a
                                seasoned speaker or taking part for the first time, this is a welcoming stage
                                to sharpen your reasoning and your voice.

                                Format and Schedule
                                The tournament follows British Parliamentary rules. Preliminary rounds will
                                run online before the top sixteen speakers meet on site in the Student Center
                                Hall. Registration closes eight days from today, and the final takes place
                                twenty-five days from today.

                                What to Prepare
                                Motions will be released thirty minutes before each round. Bring a notebook,
                                arrive early, and keep an eye on the contest board for the draw. Judges will
                                assess argumentation, structure, and delivery.

                                Contact
                                Questions can be sent to debate@amilingo.example. We look forward to hearing
                                your case.
                                """)
                        .createdBy(0L)
                        .build(),
                Competition.builder()
                        .title("English Reading Sprint")
                        .category("Reading")
                        .organizer("Library Learning Commons")
                        .location("Online")
                        .contestDate(today.plusDays(38))
                        .registrationDeadline(today.plusDays(15))
                        .cancellationDeadline(today.plusDays(12))
                        .submissionDeadline(today.plusDays(36))
                        .capacity(80)
                        .requiresApproval(false)
                        .registrationMode(RegistrationMode.INDIVIDUAL)
                        .resultsPublished(false)
                        .judgeDeadline(today.plusDays(40))
                        .contact("library@amilingo.example")
                        .description("Read four short texts in two hours and answer comprehension questions. "
                                + "Participants receive a reading list and a certificate of completion.")
                        .article("""
                                Dear readers,

                                The Library Learning Commons is pleased to host the English Reading Sprint,
                                a focused two-hour session for students who enjoy reading under a friendly
                                clock. Four short texts, one set of questions, and plenty of discussion.

                                Format and Schedule
                                The sprint takes place online. Registered participants receive the reading
                                list one week in advance. Registration closes fifteen days from today, and
                                the sprint is held thirty-eight days from today.

                                Prizes
                                Every finisher receives a certificate. The three highest scores also receive
                                book vouchers from the campus bookstore.

                                Contact
                                Please contact library@amilingo.example for accessibility arrangements or
                                questions about the reading list.
                                """)
                        .createdBy(DEMO_USER_ID)
                        .build(),
                Competition.builder()
                        .title("Listening & Note-taking Workshop")
                        .category("Listening")
                        .organizer("AmiLingo Academic Center")
                        .location("Teaching Building A301")
                        .contestDate(today.plusDays(30))
                        .registrationDeadline(today.plusDays(25))
                        .cancellationDeadline(today.plusDays(22))
                        .submissionDeadline(today.plusDays(29))
                        .capacity(50)
                        .requiresApproval(true)
                        .registrationMode(RegistrationMode.INDIVIDUAL)
                        .resultsPublished(false)
                        .judgeDeadline(today.plusDays(32))
                        .contact("listening@amilingo.example")
                        .description("A practical workshop on listening strategies and structured note-taking, "
                                + "followed by a short assessed task. Seats are confirmed after teacher approval.")
                        .article("""
                                Dear students,

                                Good listening is a skill, not a talent. This workshop breaks down how to
                                follow lectures, capture key ideas, and review notes efficiently.

                                Format and Schedule
                                The session combines a forty-minute talk, guided practice with authentic
                                audio, and a short assessed task. Registration closes twenty-five days from
                                today, and the workshop runs thirty days from today in Teaching Building A301.

                                Registration
                                Seats are limited to fifty and confirmed after teacher approval. Please
                                register early so we can prepare your practice materials.

                                Contact
                                Write to listening@amilingo.example if you need a different session time.
                                """)
                        .createdBy(DEMO_USER_ID)
                        .build(),
                Competition.builder()
                        .title("Vocabulary Bee")
                        .category("Vocabulary")
                        .organizer("English Corner Club")
                        .location("Online")
                        .contestDate(today.plusDays(22))
                        .registrationDeadline(today.plusDays(10))
                        .cancellationDeadline(today.plusDays(8))
                        .submissionDeadline(today.plusDays(20))
                        .capacity(120)
                        .requiresApproval(false)
                        .registrationMode(RegistrationMode.INDIVIDUAL)
                        .resultsPublished(false)
                        .judgeDeadline(today.plusDays(24))
                        .contact("vocab@amilingo.example")
                        .description("Three rapid rounds of spelling, collocation, and word-building challenges. "
                                + "A fast and friendly event for vocabulary lovers of every level.")
                        .article("""
                                Dear word lovers,

                                The English Corner Club welcomes you to the Vocabulary Bee, three rapid
                                rounds of spelling, collocation, and word building. No preparation beyond
                                curiosity is required.

                                Format and Schedule
                                The event runs online with a live host. Registration closes ten days from
                                today, and the bee takes place twenty-two days from today.

                                Prizes and Contact
                                Top scorers receive certificates and small book prizes. For questions,
                                contact vocab@amilingo.example.
                                """)
                        .createdBy(DEMO_USER_ID)
                        .build(),
                Competition.builder()
                        .title("Intercultural Communication Fair")
                        .category("Culture")
                        .organizer("Global Engagement Office")
                        .location("Campus Quad")
                        .contestDate(today.plusDays(55))
                        .registrationDeadline(today.plusDays(45))
                        .cancellationDeadline(today.plusDays(40))
                        .submissionDeadline(today.plusDays(53))
                        .capacity(100)
                        .requiresApproval(true)
                        .registrationMode(RegistrationMode.INDIVIDUAL)
                        .resultsPublished(false)
                        .judgeDeadline(today.plusDays(57))
                        .contact("global@amilingo.example")
                        .description("Present a culture, a tradition, or a story from around the world in a five-minute "
                                + "booth talk. Teams are welcome to share a booth. Teacher approval is required.")
                        .article("""
                                Dear global citizens,

                                The Global Engagement Office invites you to the Intercultural Communication
                                Fair, a celebration of the languages and traditions that meet on our campus.

                                Format and Schedule
                                Each participant or team prepares a five-minute booth talk and a small
                                display. Registration closes forty-five days from today, and the fair opens
                                fifty-five days from today on the Campus Quad. Teacher approval is required
                                to confirm your booth.

                                Contact
                                For booth guidelines and accessibility requests, contact global@amilingo.example.
                                """)
                        .createdBy(DEMO_USER_ID)
                        .build(),
                Competition.builder()
                        .title("AI Prompt Writing Contest")
                        .category("Technology")
                        .organizer("Digital Literacy Lab")
                        .location("Online")
                        .contestDate(today.plusDays(70))
                        .registrationDeadline(today.plusDays(60))
                        .cancellationDeadline(today.plusDays(55))
                        .submissionDeadline(today.plusDays(68))
                        .capacity(70)
                        .requiresApproval(false)
                        .registrationMode(RegistrationMode.INDIVIDUAL)
                        .resultsPublished(false)
                        .blindReview(true)
                        .judgeDeadline(today.plusDays(72))
                        .contact("ai@amilingo.example")
                        .description("Write clear, effective prompts for real tasks, explain your reasoning, and "
                                + "compare results. Submissions are judged blind on clarity and usefulness.")
                        .article("""
                                Dear innovators,

                                The Digital Literacy Lab invites you to the AI Prompt Writing Contest, a
                                challenge about communicating with machines clearly and responsibly.

                                Format and Schedule
                                Submit three prompts for everyday tasks, a short explanation of your
                                choices, and a comparison of the outputs. Judging is blind. Registration
                                closes sixty days from today, and submissions are due sixty-eight days from
                                today.

                                Judging
                                Entries are scored on clarity, usefulness, and responsible use. Results are
                                published after the judging deadline.

                                Contact
                                Reach the lab at ai@amilingo.example.
                                """)
                        .createdBy(DEMO_USER_ID)
                        .build()
        );
    }

    private List<ExamEvent> ensureExamEvents() {
        if (examEventRepository.count() > 0) {
            return examEventRepository.findAllByOrderByTestDateAsc();
        }
        LocalDate today = LocalDate.now();
        List<ExamEvent> events = List.of(
                ExamEvent.builder()
                        .examType("IELTS").name("IELTS Academic — Beijing").region("Beijing")
                        .testDate(today.plusDays(12)).registrationDeadline(today.plusDays(5))
                        .seatsTotal(40).seatsLeft(7).status("OPEN").build(),
                ExamEvent.builder()
                        .examType("TOEFL").name("TOEFL iBT — Shanghai").region("Shanghai")
                        .testDate(today.plusDays(20)).registrationDeadline(today.plusDays(10))
                        .seatsTotal(60).seatsLeft(22).status("OPEN").build(),
                ExamEvent.builder()
                        .examType("CET-4").name("CET-4 — Campus Test Center").region("Campus")
                        .testDate(today.plusDays(28)).registrationDeadline(today.plusDays(14))
                        .seatsTotal(200).seatsLeft(96).status("OPEN").build(),
                ExamEvent.builder()
                        .examType("CET-6").name("CET-6 — Campus Test Center").region("Campus")
                        .testDate(today.plusDays(28)).registrationDeadline(today.plusDays(14))
                        .seatsTotal(180).seatsLeft(54).status("OPEN").build(),
                ExamEvent.builder()
                        .examType("TEM-8").name("TEM-8 — School of Foreign Languages").region("Campus")
                        .testDate(today.plusDays(45)).registrationDeadline(today.plusDays(25))
                        .seatsTotal(120).seatsLeft(31).status("OPEN").build(),
                ExamEvent.builder()
                        .examType("Duolingo").name("Duolingo English Test — Online").region("Online")
                        .testDate(today.plusDays(8)).registrationDeadline(today.plusDays(3))
                        .seatsTotal(999).seatsLeft(412).status("OPEN").build()
        );
        examEventRepository.saveAll(events);
        log.info("Contest seed completed: {} exam event(s) created", events.size());
        return events;
    }

    private void seedRegistrations(List<Competition> competitions) {
        if (registrationRepository.count() > 0) {
            return;
        }
        register(competitions, "Multilingual Translation Challenge", RegistrationStatus.REGISTERED);
        register(competitions, "Campus Writing Marathon", RegistrationStatus.REGISTERED);
        register(competitions, "English Reading Sprint", RegistrationStatus.REGISTERED);
        register(competitions, "Listening & Note-taking Workshop", RegistrationStatus.WAITLIST);
        register(competitions, "Intercultural Communication Fair", RegistrationStatus.PENDING);
        register(competitions, "Vocabulary Bee", RegistrationStatus.CANCELLED);
    }

    private void register(List<Competition> competitions, String title, RegistrationStatus status) {
        Competition competition = findCompetition(competitions, title);
        if (competition == null) {
            return;
        }
        registrationRepository.save(ContestRegistration.builder()
                .contestId(competition.getId())
                .userId(DEMO_USER_ID)
                .status(status)
                .build());
    }

    private void seedSubmissions(List<Competition> competitions) {
        if (submissionRepository.count() > 0) {
            return;
        }
        submit(competitions, "Multilingual Translation Challenge",
                "Literary and business translation set",
                "Attached are my translations for the literary passage and the business memo. "
                        + "I kept the original tone in the first and prioritised clarity in the second.",
                "https://portfolio.amilingo.example/translation");
        submit(competitions, "Campus Writing Marathon",
                "The Quiet City — short fiction",
                "A quiet city is not an empty one. This story follows a night-shift librarian who "
                        + "notices the small rituals that keep a neighbourhood awake.",
                "");
        submit(competitions, "English Reading Sprint",
                "Reading sprint answer sheet",
                "Answers to all four passages, with notes on the two questions that required inference.",
                "");
    }

    private void submit(List<Competition> competitions, String contestTitle, String workTitle,
                        String content, String link) {
        Competition competition = findCompetition(competitions, contestTitle);
        if (competition == null) {
            return;
        }
        submissionRepository.save(ContestSubmission.builder()
                .contestId(competition.getId())
                .userId(DEMO_USER_ID)
                .title(workTitle)
                .content(content)
                .link(link)
                .status(SubmissionStatus.SUBMITTED)
                .build());
    }

    private void seedNotifications(List<Competition> competitions) {
        if (notificationRepository.count() > 0) {
            return;
        }
        notifyUser(competitions, "Multilingual Translation Challenge", "REGISTRATION_APPROVED",
                "Your registration for \"Multilingual Translation Challenge\" was approved.", true, 6);
        notifyUser(competitions, "Campus Writing Marathon", "RESULTS_PUBLISHED",
                "Results for \"Campus Writing Marathon\" are now available.", true, 5);
        notifyUser(competitions, "English Reading Sprint", "DEADLINE_REMINDER",
                "\"English Reading Sprint\" starts in three days. Check the reading list.", false, 3);
        notifyUser(competitions, "Listening & Note-taking Workshop", "REGISTRATION_WAITLISTED",
                "The workshop is full. You are on the waitlist and will be notified if a seat opens.", false, 2);
        notifyUser(competitions, "Vocabulary Bee", "REGISTRATION_CANCELLED",
                "Your registration for \"Vocabulary Bee\" was cancelled.", false, 1);
        notifyUser(competitions, "Intercultural Communication Fair", "REGISTRATION_PENDING",
                "Your registration request for \"Intercultural Communication Fair\" is awaiting approval.", false, 0);
    }

    private void notifyUser(List<Competition> competitions, String contestTitle, String type,
                            String message, boolean read, int daysAgo) {
        Competition competition = findCompetition(competitions, contestTitle);
        if (competition == null) {
            return;
        }
        notificationRepository.save(ContestNotification.builder()
                .userId(DEMO_USER_ID)
                .contestId(competition.getId())
                .type(type)
                .message(message)
                .read(read)
                .createdAt(LocalDateTime.now().minusDays(daysAgo))
                .build());
    }

    private void seedSeatSubscriptions(List<ExamEvent> events) {
        if (seatSubscriptionRepository.count() > 0 || events.isEmpty()) {
            return;
        }
        int count = Math.min(3, events.size());
        List<SeatSubscription> subscriptions = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            subscriptions.add(SeatSubscription.builder()
                    .userId(DEMO_USER_ID)
                    .eventId(events.get(i).getId())
                    .active(true)
                    .build());
        }
        seatSubscriptionRepository.saveAll(subscriptions);
    }

    private Competition findCompetition(List<Competition> competitions, String title) {
        return competitions.stream()
                .filter(item -> title.equals(item.getTitle()))
                .findFirst()
                .orElse(null);
    }
}