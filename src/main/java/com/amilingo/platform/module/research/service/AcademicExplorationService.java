package com.amilingo.platform.module.research.service;

import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service @RequiredArgsConstructor
public class AcademicExplorationService {
    private final AcademicExplorationRepository profiles;
    private final AcademicExplorationItemRepository items;
    public record ProfileRequest(String goal,String interest,String experience,String weeklyTime) {}
    public record Guide(String topic,String summary,String firstStep) {}
    public record Readiness(boolean hasTime,boolean hasExperience,String nextStep,List<String> questions) {}
    private static final Set<String> GOALS=Set.of("UNSURE","EXPLORE","LEARN","PAUSE");
    private static final Set<String> EXPERIENCE=Set.of("NONE","SOME","PROJECT");
    private static final Set<String> TIME=Set.of("UNSURE","NONE","ONE_TO_THREE","FOUR_PLUS");

    public AcademicExploration profile(Long userId){return profiles.findById(userId).orElse(null);}
    @Transactional public AcademicExploration save(Long userId,ProfileRequest request){
        if(request==null||!GOALS.contains(request.goal())||!EXPERIENCE.contains(request.experience())||!TIME.contains(request.weeklyTime()))throw new IllegalArgumentException("Invalid exploration choices");
        String interest=request.interest()==null?null:request.interest().trim();
        if(interest!=null&&interest.length()>200)throw new IllegalArgumentException("Interest exceeds 200 characters");
        AcademicExploration p=profiles.findById(userId).orElseGet(AcademicExploration::new);
        p.setUserId(userId);p.setGoal(request.goal());p.setInterest(interest);p.setExperience(request.experience());p.setWeeklyTime(request.weeklyTime());p.setUpdatedAt(LocalDateTime.now());
        return profiles.save(p);
    }
    public List<Guide> guides(){return List.of(
        new Guide("RESEARCH","Explore a question with guidance and a team.","Read about a field or try a small task."),
        new Guide("PAPER","Communicate a completed study with evidence.","First define a research question and discuss it with a supervisor."),
        new Guide("PATENT","Document a technical solution for professional review.","Discuss the idea with a supervisor or university office before disclosure."));}
    public Readiness readiness(Long userId){
        AcademicExploration p=profile(userId);
        if(p==null)return new Readiness(false,false,"LEARN_FIRST",questions());
        boolean time=Set.of("ONE_TO_THREE","FOUR_PLUS").contains(p.getWeeklyTime());
        boolean experience=!"NONE".equals(p.getExperience());
        String next="PAUSE".equals(p.getGoal())||"NONE".equals(p.getWeeklyTime())?"PAUSE":"EXPLORE".equals(p.getGoal())&&time?"TRY_SMALL_ACTIVITY":"LEARN_FIRST";
        return new Readiness(time,experience,next,questions());
    }
    private List<String> questions(){return List.of("What question interests you?","How much time can you commit alongside classes?","What skills or guidance would you need?");}
    public List<AcademicExplorationItem> list(Long userId){return items.findByUserIdOrderByCreatedAtAscIdAsc(userId);}
    @Transactional public AcademicExplorationItem add(Long userId,String text){
        if(text==null||text.isBlank()||text.trim().length()>500)throw new IllegalArgumentException("Item text must be 1–500 characters");
        AcademicExplorationItem item=new AcademicExplorationItem();item.setUserId(userId);item.setText(text.trim());item.setCreatedAt(LocalDateTime.now());return items.save(item);
    }
    @Transactional public void remove(Long userId,Long itemId){
        AcademicExplorationItem item=items.findById(itemId).orElseThrow(()->new IllegalArgumentException("Item not found"));
        if(!userId.equals(item.getUserId()))throw new SecurityException("Item belongs to another user");items.delete(item);
    }
}
