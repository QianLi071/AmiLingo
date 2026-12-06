package com.amilingo.platform.module.research.service;
import com.amilingo.platform.module.research.entity.*;
import com.amilingo.platform.module.research.repository.*;
import com.amilingo.platform.module.paper.dto.PaperDTO;
import com.amilingo.platform.module.paper.service.PaperService;
import com.amilingo.platform.module.research.dto.ResearchProjectDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
@Service @RequiredArgsConstructor
public class AcademicDecisionService {
 private final AcademicGuidanceChannelRepository channels;
 private final AcademicDecisionRecordRepository records;
 private final PaperService papers;
 private final ResearchProjectService projects;
 public record ChannelRequest(String name,String kind,String sourceUrl,String contactInstructions){}
 public record DecisionRequest(String kind,String title,String description,String evidence,String concerns,String decision){}
 public record Checklist(String kind,List<String> questions,List<String> missing){}
 public record Transfer(String kind,Long id){}
 private static final Set<String> KINDS=Set.of("GENERAL","PAPER","PATENT","RESEARCH","CONTACT");
 private static final Set<String> DECISIONS=Set.of("UNDECIDED","PROCEED","LATER","DECLINE");
 public List<AcademicGuidanceChannel> channels(Long user){return channels.findByOwnerUserIdOrderByUpdatedAtDesc(user);}
 @Transactional public AcademicGuidanceChannel saveChannel(Long user,ChannelRequest r){
  if(r==null||blank(r.name())||r.name().length()>150||!Set.of("SUPERVISOR","LAB","OFFICE","OTHER").contains(r.kind()))throw new IllegalArgumentException("Invalid guidance channel");
  if(r.sourceUrl()!=null&&!r.sourceUrl().isBlank()){try{var uri=java.net.URI.create(r.sourceUrl());if(!Set.of("http","https").contains(uri.getScheme()))throw new IllegalArgumentException("Invalid source URL");}catch(Exception e){throw new IllegalArgumentException("Invalid source URL");}}
  AcademicGuidanceChannel c=new AcademicGuidanceChannel();c.setOwnerUserId(user);c.setName(r.name().trim());c.setKind(r.kind());c.setSourceUrl(r.sourceUrl());c.setContactInstructions(r.contactInstructions());c.setUpdatedAt(LocalDateTime.now());return channels.save(c);
 }
 public List<String> contactQuestions(){return List.of("What work would I do?","How much time is expected each week?","What guidance is available?","How are contributions acknowledged?","Can I step back if my coursework changes?");}
 public String contactDraft(Long user,Long id){AcademicDecisionRecord r=owned(user,id);if(!"CONTACT".equals(r.getKind()))throw new IllegalArgumentException("Not a contact preparation record");return "Hello, I am interested in "+safe(r.getTitle())+". "+safe(r.getDescription())+" I would appreciate a chance to ask about the work and expected time commitment.";}
 public List<AcademicDecisionRecord> records(Long user){return records.findByUserIdOrderByUpdatedAtDesc(user);}
 @Transactional public AcademicDecisionRecord save(Long user,DecisionRequest r){
  if(r==null||!KINDS.contains(r.kind())||!DECISIONS.contains(r.decision()))throw new IllegalArgumentException("Invalid exploration decision");
  if(r.title()!=null&&r.title().length()>200)throw new IllegalArgumentException("Title too long");
  AcademicDecisionRecord d=new AcademicDecisionRecord();d.setUserId(user);d.setKind(r.kind());d.setTitle(r.title());d.setDescription(r.description());d.setEvidence(r.evidence());d.setConcerns(r.concerns());d.setDecision(r.decision());d.setUpdatedAt(LocalDateTime.now());return records.save(d);
 }
 private AcademicDecisionRecord owned(Long user,Long id){AcademicDecisionRecord d=records.findById(id).orElseThrow(()->new IllegalArgumentException("Record not found"));if(!user.equals(d.getUserId()))throw new SecurityException("Record belongs to another user");return d;}
 public Checklist checklist(Long user,Long id){AcademicDecisionRecord r=owned(user,id);List<String> questions=switch(r.getKind()){
  case "PAPER" -> List.of("What is the research question?","What evidence is available?","What related work has been reviewed?","Who can advise on the manuscript?");
  case "PATENT" -> List.of("What technical problem is solved?","How does the solution differ?","What has already been disclosed?","Which supervisor or university office can advise?");
  default -> List.of("What do I hope to learn?","How much time can I commit?","Who can guide me?");};
  List<String> missing=new ArrayList<>();if(blank(r.getTitle()))missing.add("title");if(blank(r.getDescription()))missing.add("description");if(blank(r.getEvidence()))missing.add("evidence or supporting material");return new Checklist(r.getKind(),questions,missing);
 }
 @Transactional public Transfer transfer(Long user,Long id){AcademicDecisionRecord r=owned(user,id);if(!"PROCEED".equals(r.getDecision()))throw new IllegalStateException("The student has not chosen to proceed");if(!checklist(user,id).missing().isEmpty())throw new IllegalStateException("Complete the preparation record first");
  if("PAPER".equals(r.getKind())){if(r.getPaperId()!=null)return new Transfer("PAPER",r.getPaperId());PaperDTO dto=new PaperDTO();dto.setUserId(user);dto.setTitle(r.getTitle());dto.setResearchQuestion(r.getDescription());dto.setTopicBackground(r.getEvidence());dto.setStatus("WRITING");dto.setTopicStatus("DRAFT");Long created=papers.create(dto).getId();r.setPaperId(created);records.save(r);return new Transfer("PAPER",created);}
  if("RESEARCH".equals(r.getKind())){if(r.getProjectId()!=null)return new Transfer("RESEARCH",r.getProjectId());ResearchProjectDTO dto=new ResearchProjectDTO();dto.setUserId(user);dto.setProjectName(r.getTitle());dto.setDescription(r.getDescription());dto.setOutcome(r.getEvidence());dto.setApplicationStatus("DRAFT");dto.setStatus("ONGOING");Long created=projects.create(dto).getId();r.setProjectId(created);records.save(r);return new Transfer("RESEARCH",created);}
  throw new IllegalStateException("This preparation remains a consultation record; no formal application is created");
 }
 private boolean blank(String s){return s==null||s.isBlank();}private String safe(String s){return s==null?"the topic":s.trim();}
}
