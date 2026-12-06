package com.amilingo.platform.module.patent.service;

import com.amilingo.platform.module.patent.dto.PatentOperationsDTO.*;
import com.amilingo.platform.module.patent.dto.PatentWorkflowDTO.*;
import com.amilingo.platform.module.patent.entity.*;
import com.amilingo.platform.module.patent.repository.*;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PatentStageTwoTest {
 final PatentRepository patents=mock(PatentRepository.class);
 final PatentDocumentRepository documents=mock(PatentDocumentRepository.class);
 final PatentClaimRepository claims=mock(PatentClaimRepository.class);
 final PatentOfficeActionRepository actions=mock(PatentOfficeActionRepository.class);
 final PatentDeadlineRepository deadlines=mock(PatentDeadlineRepository.class);
 final PatentFeeRepository fees=mock(PatentFeeRepository.class);
 final PatentDisclosureRepository disclosures=mock(PatentDisclosureRepository.class);
 final PatentStatusHistoryRepository history=mock(PatentStatusHistoryRepository.class);
 final PatentProjectLinkRepository links=mock(PatentProjectLinkRepository.class);
 final PatentMaterialCardRepository cards=mock(PatentMaterialCardRepository.class);
 final PatentInventorRepository inventors=mock(PatentInventorRepository.class);
 PatentOperationsService ops=new PatentOperationsService(patents,documents,claims,actions,deadlines,fees,history);
 PatentWorkflowService workflow=new PatentWorkflowService(patents,disclosures,history,links,cards,inventors);
 Patent patent;
 @BeforeEach void setup(){patent=Patent.builder().id(1L).userId(7L).status("DISCLOSURE_DRAFT").build();when(patents.findById(1L)).thenReturn(Optional.of(patent));}
 @Test void genericStatusCannotBypassDisclosureReview(){
  assertThrows(IllegalStateException.class,()->workflow.changeStatus(1L,new StatusChangeRequest(7L,"DISCLOSURE_REVIEW",LocalDate.now(),null,List.of(),null,null)));
  patent.setStatus("DISCLOSURE_REVIEW");assertThrows(IllegalStateException.class,()->workflow.changeStatus(1L,new StatusChangeRequest(7L,"MATERIAL_PREPARATION",LocalDate.now(),null,List.of(),null,null)));verify(patents,never()).save(any());
 }
 @Test void submissionRequiresCompleteDisclosureAndResetsOldReview(){
  var d=PatentDisclosure.builder().patentId(1L).status("RETURNED").reviewedBy(9L).reviewOpinion("修改").build();when(disclosures.findByPatentId(1L)).thenReturn(Optional.of(d));
  assertThrows(IllegalArgumentException.class,()->workflow.actDisclosure(1L,new DisclosureActionRequest(7L,"SUBMIT",null)));
  d.setTechnicalProblem("问题");d.setTechnicalSolution("方案");d.setInnovations("创新");when(disclosures.save(any())).thenAnswer(i->i.getArgument(0));
  workflow.actDisclosure(1L,new DisclosureActionRequest(7L,"SUBMIT",null));assertEquals("PENDING_REVIEW",d.getStatus());assertNull(d.getReviewedBy());assertNull(d.getReviewOpinion());assertEquals("DISCLOSURE_REVIEW",patent.getStatus());
 }
 @Test void inventorEditsRequireReconfirmation(){
  var inventor=PatentInventor.builder().id(3L).patentId(1L).userId(8L).inventorOrder(1).confirmationStatus("CONFIRMED").confirmedAt(LocalDateTime.now()).build();when(inventors.findById(3L)).thenReturn(Optional.of(inventor));when(inventors.save(any())).thenAnswer(i->i.getArgument(0));
  workflow.updateInventor(3L,new InventorRequest(7L,8L,"更新姓名",null,1,true,"贡献",null,null));assertEquals("PENDING",inventor.getConfirmationStatus());assertNull(inventor.getConfirmedAt());
  assertThrows(SecurityException.class,()->workflow.confirmInventor(3L,new InventorConfirmationRequest(7L,"CONFIRMED")));
  workflow.confirmInventor(3L,new InventorConfirmationRequest(8L,"CONFIRMED"));assertNotNull(inventor.getConfirmedAt());
  inventor.setUserId(null);assertThrows(SecurityException.class,()->workflow.confirmInventor(3L,new InventorConfirmationRequest(8L,"CONFIRMED")));
 }
 @Test void claimCycleRejectedBeforeSnapshotChanges(){
  var first=PatentClaim.builder().id(10L).patentId(1L).claimNo(1).versionNo(1).currentVersion(true).build();var second=PatentClaim.builder().id(11L).patentId(1L).claimNo(2).parentClaimNo(1).currentVersion(true).build();
  when(claims.findById(10L)).thenReturn(Optional.of(first));when(claims.existsByPatentIdAndClaimNoAndCurrentVersionTrue(1L,2)).thenReturn(true);when(claims.findByPatentIdAndCurrentVersionTrueOrderByClaimNoAsc(1L)).thenReturn(List.of(first,second));
  assertThrows(IllegalArgumentException.class,()->ops.reviseClaim(10L,new ClaimRequest(7L,1,"DEPENDENT",2,"内容",null,null)));assertTrue(first.getCurrentVersion());verify(claims,never()).save(any());
 }
 @Test void validClaimRevisionPreservesOldContent(){
  var old=PatentClaim.builder().id(10L).patentId(1L).claimNo(1).versionNo(1).currentVersion(true).content("原文").build();when(claims.findById(10L)).thenReturn(Optional.of(old));when(claims.findByPatentIdAndClaimNoOrderByVersionNoDesc(1L,1)).thenReturn(List.of(old));when(claims.save(any())).thenAnswer(i->i.getArgument(0));
  var next=ops.reviseClaim(10L,new ClaimRequest(7L,1,"INDEPENDENT",null,"新文",null,null));assertEquals(2,next.getVersionNo());assertEquals("原文",old.getContent());assertFalse(old.getCurrentVersion());assertTrue(next.getCurrentVersion());
 }
 PatentFee fee(String currency){return PatentFee.builder().id(2L).patentId(1L).type("APPLICATION").amount(new BigDecimal("100")).currency(currency).status("UNPAID").build();}
 @Test void currenciesAreSummedSeparately(){when(fees.findByPatentIdOrderByDueDateAscIdAsc(1L)).thenReturn(List.of(fee("CNY"),fee("USD")));assertThrows(IllegalArgumentException.class,()->ops.feeSummary(1L,7L));var result=ops.feeSummaries(1L,7L);assertEquals(2,result.size());assertEquals(new BigDecimal("100"),result.get("CNY").totalPayable());assertEquals(new BigDecimal("100"),result.get("USD").totalUnpaid());}
 @Test void receiptMustBelongToActiveDocumentAndFuturePaymentRejected(){
  var f=fee("CNY");when(fees.findById(2L)).thenReturn(Optional.of(f));
  assertThrows(IllegalArgumentException.class,()->ops.payFee(2L,new FeePaymentRequest(7L,LocalDate.now().plusDays(1),null)));
  assertThrows(IllegalArgumentException.class,()->ops.payFee(2L,new FeePaymentRequest(7L,LocalDate.now(),"other-key")));assertEquals("UNPAID",f.getStatus());
  when(documents.findByPatentIdAndStatusOrderByCreatedAtDesc(1L,"ACTIVE")).thenReturn(List.of(PatentDocument.builder().storageKey("receipt").build()));when(fees.save(any())).thenAnswer(i->i.getArgument(0));ops.payFee(2L,new FeePaymentRequest(7L,LocalDate.now(),"receipt"));assertEquals("PAID",f.getStatus());assertThrows(IllegalStateException.class,()->ops.payFee(2L,new FeePaymentRequest(7L,LocalDate.now(),"receipt")));assertThrows(IllegalArgumentException.class,()->ops.deleteFee(2L,7L));
 }
 @Test void deadlineCannotFinishWithoutResponse(){var a=PatentOfficeAction.builder().id(3L).patentId(1L).status("PENDING").build();var d=PatentDeadline.builder().id(4L).patentId(1L).relatedRecordId(3L).type("OFFICE_ACTION_RESPONSE").status("PENDING").build();when(actions.findById(3L)).thenReturn(Optional.of(a));when(deadlines.findById(4L)).thenReturn(Optional.of(d));assertThrows(IllegalStateException.class,()->ops.updateDeadlineStatus(4L,new DeadlineStatusRequest(7L,"COMPLETED")));assertEquals("PENDING",d.getStatus());a.setStatus("RESPONDED");assertThrows(IllegalStateException.class,()->ops.updateDeadlineStatus(4L,new DeadlineStatusRequest(7L,"PENDING")));}
 @Test void completedDeadlinesAreNotShownAsOverdue(){when(deadlines.findByPatentIdOrderByDueDateAsc(1L)).thenReturn(List.of(PatentDeadline.builder().id(4L).patentId(1L).status("COMPLETED").dueDate(LocalDate.now().minusDays(10)).build()));assertEquals("CLOSED",ops.deadlines(1L,7L).getFirst().urgency());}
 @Test void pendingOfficeActionPreventsAnotherRound(){when(actions.findByPatentIdOrderByRoundNoDesc(1L)).thenReturn(List.of(PatentOfficeAction.builder().status("PENDING").build()));assertThrows(IllegalStateException.class,()->ops.createOfficeAction(1L,new OfficeActionRequest(7L,"OFFICE_ACTION",LocalDate.now(),LocalDate.now().plusDays(30),"意见",null,List.of())));verify(actions,never()).save(any());}
 @Test void replyPreservesAttachmentsAndRejectsForeignClaim(){var a=PatentOfficeAction.builder().id(3L).patentId(1L).status("PENDING").attachments("notice.pdf").build();when(actions.findById(3L)).thenReturn(Optional.of(a));when(claims.findById(20L)).thenReturn(Optional.of(PatentClaim.builder().patentId(2L).build()));assertThrows(IllegalArgumentException.class,()->ops.respondOfficeAction(3L,new OfficeActionResponseRequest(7L,"答复",20L,null)));when(actions.save(any())).thenAnswer(i->i.getArgument(0));ops.respondOfficeAction(3L,new OfficeActionResponseRequest(7L,"答复",null,null));assertEquals("notice.pdf",a.getAttachments());assertEquals("RESPONDED",a.getStatus());}
 @Test void nonOwnerCannotAccessOperations(){assertThrows(SecurityException.class,()->ops.claims(1L,9L));assertThrows(SecurityException.class,()->ops.feeSummaries(1L,9L));assertThrows(SecurityException.class,()->workflow.cards(1L,9L));}
 @Test void officeActionResponseUpdatesPatentAndHistory(){
  patent.setStatus("SUBSTANTIVE_EXAM");when(actions.save(any())).thenAnswer(i->{PatentOfficeAction a=i.getArgument(0);a.setId(3L);return a;});
  var action=ops.createOfficeAction(1L,new OfficeActionRequest(7L,"OFFICE_ACTION",LocalDate.now(),LocalDate.now().plusDays(30),"意见",null,List.of()));assertEquals("OFFICE_ACTION",patent.getStatus());
  when(actions.findById(3L)).thenReturn(Optional.of(action));ops.respondOfficeAction(3L,new OfficeActionResponseRequest(7L,"已修改",null,null));assertEquals("RESPONSE_SUBMITTED",patent.getStatus());verify(history,times(2)).save(any());
 }
 @Test void sourceCardRequiresDisclosureAndLinkedResearchDeliverable(){
  var missing=new MaterialCardRequest(7L,"PROBLEM","问题",null,null,null,null,null,null,null,null,"DISCLOSURE",null);
  assertThrows(IllegalArgumentException.class,()->workflow.createCard(1L,missing));
  var foreign=new MaterialCardRequest(7L,"PROBLEM","问题",null,null,null,null,null,null,null,null,"RESEARCH_DELIVERABLE",99L);
  assertThrows(IllegalArgumentException.class,()->workflow.createCard(1L,foreign));verify(cards,never()).save(any());
 }
 @Test void stateDateCannotPrecedeHistory(){patent.setStatus("FILED");when(history.findByPatentIdOrderByEffectiveDateDescIdDesc(1L)).thenReturn(List.of(PatentStatusHistory.builder().effectiveDate(LocalDate.now()).build()));assertThrows(IllegalArgumentException.class,()->workflow.changeStatus(1L,new StatusChangeRequest(7L,"ACCEPTED",LocalDate.now().minusDays(1),null,List.of(),null,null)));}
}
