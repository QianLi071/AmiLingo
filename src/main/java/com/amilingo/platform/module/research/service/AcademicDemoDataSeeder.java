package com.amilingo.platform.module.research.service;

import com.amilingo.platform.module.paper.entity.Paper;
import com.amilingo.platform.module.paper.repository.PaperRepository;
import com.amilingo.platform.module.paper.entity.PaperDraftVersion;
import com.amilingo.platform.module.paper.entity.PaperOutlineSection;
import com.amilingo.platform.module.paper.repository.PaperDraftVersionRepository;
import com.amilingo.platform.module.paper.repository.PaperOutlineSectionRepository;
import com.amilingo.platform.module.patent.entity.Patent;
import com.amilingo.platform.module.patent.repository.PatentRepository;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.user.repository.UserRepository;
import com.amilingo.platform.module.user.entity.user.User;
import com.amilingo.platform.common.util.Snowflake;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Optional, idempotent academic fixtures for an existing account in a local dev database. */
@Component @Profile("dev") @RequiredArgsConstructor
public class AcademicDemoDataSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final PaperRepository papers;
    private final PatentRepository patents;
    private final ResearchProjectRepository projects;
    private final ProjectTaskRepository tasks;
    private final ResearchTimeEntryRepository entries;
    private final AcademicExplorationRepository explorations;
    private final ProjectMilestoneRepository milestones;
    private final ResearchTimeAllocationRepository allocations;
    private final ResearchTimeBlockRepository blocks;
    private final PaperDraftVersionRepository versions;
    private final PaperOutlineSectionRepository outlines;
    private final PasswordEncoder passwordEncoder;
    @Value("${academic.demo.email:}") private String demoEmail;
    @Value("${academic.demo.password:}") private String demoPassword;

    @Override @Transactional public void run(ApplicationArguments args) {
        if (demoEmail == null || demoEmail.isBlank()) return;
        User user = users.findUserByEmail(demoEmail.trim()).orElse(null);
        if (user == null) {
            user = new User(); user.setId(Snowflake.nextId()); user.setEmail(demoEmail.trim());
            user.setUsername("academic-demo-" + user.getId()); user.setNickname("Academic Demo");
            user.setBio("Computer science, Year 3. Machine learning and embodied intelligence projects.");
            user.setPasswordHash(passwordEncoder.encode(demoPassword == null || demoPassword.isBlank()
                    ? java.util.UUID.randomUUID().toString() : demoPassword)); user = users.save(user);
        }
        if (user != null) {
            user.setNickname("Academic Demo · CS Year 3");
            user.setBio("Computer science student exploring machine learning and embodied intelligence.");
            users.save(user);
            seed(user.getId());
        }
    }

    private void seed(Long userId) {
        if (explorations.findById(userId).isEmpty()) {
            AcademicExploration profile = new AcademicExploration(); profile.setUserId(userId);
            profile.setGoal("EXPLORE"); profile.setInterest("Machine learning and embodied intelligence");
            profile.setExperience("PROJECT"); profile.setWeeklyTime("FOUR_PLUS");
            profile.setUpdatedAt(java.time.LocalDateTime.now());
            explorations.save(profile);
        }
        String paperTitle="[Demo] Vision-language policies for tabletop manipulation";
        Paper paper=papers.findByUserIdOrderByCreatedAtDesc(userId).stream().filter(p->paperTitle.equals(p.getTitle())).findFirst().orElse(null);
        if (paper==null) {
            paper = new Paper(); paper.setUserId(userId); paper.setTitle(paperTitle);
            paper.setResearchQuestion("Can lightweight visual-language representations improve simulated tabletop pick-and-place performance?");
            paper.setResearchDirection("Machine learning / embodied intelligence"); paper.setTopicStatus("CONFIRMED"); paper.setStatus("WRITING");
            paper.setTopicBackground("Course and lab exploration over six months; results remain preliminary.");
            paper.setResearchObjective("Compare a vision-only baseline with a compact vision-language policy in simulation.");
            paper.setExpectedCompletionDate(LocalDate.now().plusMonths(2));
            paper=papers.save(paper);
        }
        seedPaperDetails(userId,paper.getId());
        if (patents.findByUserIdOrderByCreatedAtDesc(userId).stream().noneMatch(p -> "[Demo] Adaptive robot task feedback concept".equals(p.getName()))) {
            Patent patent = new Patent(); patent.setUserId(userId); patent.setName("[Demo] Adaptive robot task feedback concept");
            patent.setTechnicalField("Embodied AI and robot learning"); patent.setType("INVENTION"); patent.setStatus("DRAFT");
            patent.setAbstractText("Early idea for adaptive feedback in simulated robot tasks. No filing or ownership claim has been made.");
            patents.save(patent);
        }
        ResearchProject project = projects.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(p -> "[Demo] Embodied agent tabletop benchmark".equals(p.getProjectName())).findFirst().orElse(null);
        if (project == null) {
            project = new ResearchProject(); project.setUserId(userId); project.setProjectName("[Demo] Embodied agent tabletop benchmark");
            project.setDescription("Compare perception and policy baselines on simulated pick-and-place tasks; six months of exploratory work.");
            project.setResearchField("Machine learning / embodied intelligence"); project.setRole("Student researcher"); project.setStatus("ONGOING");
            project.setApplicationStatus("APPROVED"); project.setStartDate(LocalDate.now().minusMonths(6));project.setProgress(65);project=projects.save(project);
        }
        Long projectId = project.getId();
        ProjectTask task = tasks.findByProjectIdOrderByDueDateAscIdAsc(projectId).stream()
                .filter(t -> "Evaluate vision-language policy baseline".equals(t.getTitle())).findFirst().orElse(null);
        if (task == null) {
            task = new ProjectTask(); task.setProjectId(projectId); task.setTitle("Evaluate vision-language policy baseline");
            task.setAssigneeUserId(userId); task.setCreatedBy(userId); task.setDueDate(LocalDate.now().plusDays(7));
            task.setDescription("Run the held-out simulation suite and summarize failure cases.");task.setStatus("IN_PROGRESS");task.setProgress(65);task = tasks.save(task);
        }
        seedMilestones(projectId);
        seedHistory(userId,projectId,task.getId());
        seedUpcomingTime(userId,projectId,task.getId());
        if (projects.findByUserIdOrderByCreatedAtDesc(userId).stream().noneMatch(p->"[Demo] Lightweight image classification study".equals(p.getProjectName()))) {
            ResearchProject earlier=new ResearchProject();earlier.setUserId(userId);
            earlier.setProjectName("[Demo] Lightweight image classification study");
            earlier.setDescription("Course-linked comparison of compact convolutional and transformer baselines on a small image dataset.");
            earlier.setResearchField("Machine learning / computer vision");earlier.setRole("Student contributor");
            earlier.setStatus("COMPLETED");earlier.setApplicationStatus("APPROVED");earlier.setProgress(100);
            earlier.setStartDate(LocalDate.now().minusMonths(6));earlier.setEndDate(LocalDate.now().minusMonths(3));
            earlier.setOutcome("Completed baseline comparison and a reproducible experiment log; no publication claimed.");
            projects.save(earlier);
        }
    }

    private void seedPaperDetails(Long userId,Long paperId) {
        if (outlines.findByPaperIdOrderBySortOrderAscIdAsc(paperId).isEmpty()) {
            String[] titles={"Introduction","Related work","Method","Experiments","Discussion"};
            String[] summaries={"Problem, motivation and research question","Visual-language policies and imitation learning","Simulator, data and compact policy architecture","Baselines, success rates and failure cases","Limitations and next experiments"};
            for(int i=0;i<titles.length;i++){PaperOutlineSection section=new PaperOutlineSection();section.setPaperId(paperId);section.setTitle(titles[i]);section.setSummary(summaries[i]);section.setSortOrder(i+1);outlines.save(section);}
        }
        if (versions.findByPaperIdOrderByVersionNoDesc(paperId).isEmpty()) {
            String[] notes={"Research question and outline","Related work and baseline plan","Method and preliminary results"};
            for(int i=0;i<notes.length;i++){PaperDraftVersion version=new PaperDraftVersion();version.setPaperId(paperId);version.setVersionNo(i+1);version.setVersionType("DRAFT");version.setCreatedBy(userId);version.setCurrentVersion(i==2);version.setChangeNote("[Demo] "+notes[i]);version.setContent("[Demo] Working manuscript: "+notes[i]+". Results are preliminary and need supervisor review.");version.setWordCount(500+i*650);versions.save(version);}
        }
    }

    private void seedMilestones(Long projectId) {
        if (!milestones.findByProjectIdOrderBySortOrderAscIdAsc(projectId).isEmpty()) return;
        String[] names={"Literature and simulator setup","Vision baseline experiments","Vision-language policy evaluation","Analysis and write-up"};
        int[] progress={100,100,60,0};
        for(int i=0;i<names.length;i++){ProjectMilestone stage=new ProjectMilestone();stage.setProjectId(projectId);stage.setName(names[i]);stage.setDescription("[Demo] Six-month embodied AI research stage.");stage.setSortOrder(i+1);stage.setProgress(progress[i]);stage.setStatus(i<2?"COMPLETED":i==2?"IN_PROGRESS":"PENDING");stage.setPlannedStartDate(LocalDate.now().minusMonths(6-i*2L));stage.setPlannedEndDate(LocalDate.now().minusMonths(4-i*2L));if(i<2)stage.setCompletedDate(stage.getPlannedEndDate());milestones.save(stage);}
    }

    private void seedHistory(Long userId,Long projectId,Long taskId) {
        LocalDate today=LocalDate.now();
        List<ResearchTimeEntry> existing=entries.findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(userId,today.minusDays(185),today);
        if(existing.stream().anyMatch(e->e.getNote()!=null&&e.getNote().startsWith("[Demo] ML worklog")))return;
        String[] phases={"literature review","simulator setup","vision baseline","policy training","evaluation","paper drafting"};
        for(int week=25;week>=0;week--){
            for(int slot=0;slot<2;slot++){
                LocalDate workDay=today.minusWeeks(week).minusDays(slot==0?2:5);
                if(workDay.isBefore(today.minusMonths(6)))continue;
                ResearchTimeEntry entry=new ResearchTimeEntry();entry.setUserId(userId);entry.setProjectId(projectId);entry.setTaskId(taskId);
                entry.setWorkDate(workDay);entry.setMinutes(45+(week+slot)%4*15);
                entry.setNote("[Demo] ML worklog — "+phases[Math.min(5,(25-week)/4)]);entries.save(entry);
            }
        }
    }

    private void seedUpcomingTime(Long userId,Long projectId,Long taskId) {
        if(blocks.findByUserIdOrderByDayOfWeekAscStartMinuteAsc(userId).isEmpty()){
            for(int weekday:new int[]{2,4,6}){ResearchTimeBlock block=new ResearchTimeBlock();block.setUserId(userId);block.setDayOfWeek(weekday);block.setStartMinute(900);block.setEndMinute(990);blocks.save(block);}
        }
        LocalDate today=LocalDate.now();
        if(allocations.findByUserIdAndPlannedDateBetweenOrderByPlannedDateAsc(userId,today,today.plusDays(7)).isEmpty()){
            ResearchTimeAllocation plan=new ResearchTimeAllocation();plan.setUserId(userId);plan.setProjectId(projectId);plan.setTaskId(taskId);plan.setPlannedDate(today.plusDays(2));plan.setMinutes(60);allocations.save(plan);
        }
    }
}
