package com.amilingo.platform.module.research.service;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor
public class ResearchDiscoveryService {
 private final ExplorationActivityRepository activities;
 private final ResearchOpportunityDetailsRepository details;
 private final OpportunityBookmarkRepository bookmarks;
 private final ResearchProjectRepository projects;
 private final AcademicExplorationRepository profiles;
 public record Direction(String name,String question,String firstActivity) {}
 public record StarterTask(String type,String title,int minutes,String prerequisite,String expectedOutput) {}
 public record ActivityRequest(String type,String response,String reflection) {}
 public record OpportunityRequest(String requirements,String workingLanguage,String participationMode,Integer weeklyHours,LocalDate applicationDeadline,String preparationMaterials,String sourceUrl) {}
 public record Fit(Long projectId,String match,List<String> reasons,List<String> unknowns,ResearchOpportunityDetails details) {}
 public record Preparation(Long projectId,List<String> steps) {}
 private static final Map<String,StarterTask> TASKS=Map.of(
  "LITERATURE_SUMMARY",new StarterTask("LITERATURE_SUMMARY","Summarize an academic abstract",30,"Read a paper abstract","Question, method and finding in your own words"),
  "QUESTION_BREAKDOWN",new StarterTask("QUESTION_BREAKDOWN","Break down a research question",25,"Choose a topic of interest","A testable question and two uncertainties"),
  "DATA_ORGANIZATION",new StarterTask("DATA_ORGANIZATION","Plan a small dataset",30,"Use public or synthetic examples only","Field list and a quality checklist"));
 public List<Direction> directions(){return List.of(new Direction("Computing","How can a system solve a real problem?","QUESTION_BREAKDOWN"),new Direction("Social research","What patterns appear in a community?","LITERATURE_SUMMARY"),new Direction("Data research","How can evidence be collected and checked?","DATA_ORGANIZATION"));}
 public Collection<StarterTask> starterTasks(){return TASKS.values();}
 @Transactional public ExplorationActivity submit(Long user,ActivityRequest r){
  if(r==null||!TASKS.containsKey(r.type())||r.response()==null||r.response().isBlank()||r.response().length()>1000)throw new IllegalArgumentException("Invalid starter task response");
  if(r.reflection()!=null&&r.reflection().length()>1000)throw new IllegalArgumentException("Reflection exceeds 1000 characters");
  ExplorationActivity a=new ExplorationActivity();a.setUserId(user);a.setActivityType(r.type());a.setResponse(r.response().trim());a.setReflection(r.reflection()==null?null:r.reflection().trim());a.setCreatedAt(LocalDateTime.now());return activities.save(a);
 }
 public List<ExplorationActivity> myActivities(Long user){return activities.findByUserIdOrderByCreatedAtDesc(user);}
 @Transactional public ExplorationActivity reflect(Long user,Long id,String reflection){
  ExplorationActivity a=activities.findById(id).orElseThrow(()->new IllegalArgumentException("Activity not found"));
  if(!user.equals(a.getUserId()))throw new SecurityException("Activity belongs to another user");
  if(reflection==null||reflection.isBlank()||reflection.length()>1000)throw new IllegalArgumentException("Reflection must be 1–1000 characters");
  a.setReflection(reflection.trim());return activities.save(a);
 }
 @Transactional public ResearchOpportunityDetails updateDetails(Long user,Long projectId,OpportunityRequest r){
  ResearchProject project=projects.findById(projectId).orElseThrow(()->new IllegalArgumentException("Project not found"));
  if(!user.equals(project.getUserId()))throw new SecurityException("Only the project owner may edit opportunity details");
  if(r==null||r.weeklyHours()!=null&&(r.weeklyHours()<0||r.weeklyHours()>168))throw new IllegalArgumentException("Invalid weekly hours");
  ResearchOpportunityDetails d=details.findById(projectId).orElseGet(ResearchOpportunityDetails::new);d.setProjectId(projectId);d.setOwnerUserId(user);
  d.setRequirements(shortText(r.requirements(),300));d.setWorkingLanguage(shortText(r.workingLanguage(),100));d.setParticipationMode(shortText(r.participationMode(),100));d.setWeeklyHours(r.weeklyHours());d.setApplicationDeadline(r.applicationDeadline());d.setPreparationMaterials(shortText(r.preparationMaterials(),500));d.setSourceUrl(shortText(r.sourceUrl(),500));d.setUpdatedAt(LocalDateTime.now());return details.save(d);
 }
 private String shortText(String s,int max){if(s!=null&&s.length()>max)throw new IllegalArgumentException("Text exceeds "+max+" characters");return s==null?null:s.trim();}
 private ResearchProject available(Long id){ResearchProject p=projects.findById(id).orElseThrow(()->new IllegalArgumentException("Project not found"));if(!"APPROVED".equals(p.getApplicationStatus())||!"ONGOING".equals(p.getStatus()))throw new IllegalArgumentException("Opportunity is unavailable");return p;}
 public Fit fit(Long user,Long id){available(id);ResearchOpportunityDetails d=details.findById(id).orElse(null);AcademicExploration p=profiles.findById(user).orElse(null);List<String> reasons=new ArrayList<>(),unknown=new ArrayList<>();
  if(d==null){unknown.add("Opportunity details have not been supplied");return new Fit(id,"UNKNOWN",reasons,unknown,null);}
  if(d.getWeeklyHours()==null||p==null||"UNSURE".equals(p.getWeeklyTime()))unknown.add("Weekly time fit is unknown");
  else if("NONE".equals(p.getWeeklyTime())||"ONE_TO_THREE".equals(p.getWeeklyTime())&&d.getWeeklyHours()>3)reasons.add("Weekly time may exceed your availability");
  else reasons.add("Weekly time appears compatible");
  if(d.getRequirements()==null||d.getRequirements().isBlank())unknown.add("Entry requirements are not specified");
  if(d.getApplicationDeadline()==null)unknown.add("Application deadline is not specified");
  else if(d.getApplicationDeadline().isBefore(LocalDate.now()))reasons.add("Application deadline has passed");
  return new Fit(id,reasons.stream().anyMatch(x->x.contains("exceed")||x.contains("passed"))?"REVIEW":unknown.isEmpty()?"POSSIBLE":"UNKNOWN",reasons,unknown,d);
 }
 public Preparation preparation(Long user,Long id){Fit fit=fit(user,id);List<String> steps=new ArrayList<>(List.of("Read the project description","Prepare a short introduction and questions for the supervisor","Confirm time commitment alongside classes"));if(fit.details()!=null&&fit.details().getPreparationMaterials()!=null)steps.add("Check requested materials: "+fit.details().getPreparationMaterials());return new Preparation(id,steps);}
 @Transactional public OpportunityBookmark bookmark(Long user,Long id){available(id);return bookmarks.findByUserIdAndProjectId(user,id).orElseGet(()->{OpportunityBookmark b=new OpportunityBookmark();b.setUserId(user);b.setProjectId(id);return bookmarks.save(b);});}
 public List<Fit> saved(Long user){return bookmarks.findByUserId(user).stream().map(b->{try{return fit(user,b.getProjectId());}catch(IllegalArgumentException ex){return new Fit(b.getProjectId(),"UNAVAILABLE",List.of(),List.of(ex.getMessage()),null);}}).toList();}
 @Transactional public void unbookmark(Long user,Long id){bookmarks.findByUserIdAndProjectId(user,id).ifPresent(bookmarks::delete);}
}
