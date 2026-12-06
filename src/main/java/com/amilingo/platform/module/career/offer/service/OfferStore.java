package com.amilingo.platform.module.career.offer.service;

import com.amilingo.platform.module.career.offer.entity.OfferEntities;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** Small data-access helper for the Offer Compare tables; every workspace-owned query filters by workspace. */
@Component
public class OfferStore {

    @PersistenceContext
    private EntityManager em;

    public <T> T save(T entity) {
        em.persist(entity);
        return entity;
    }

    public <T> T merge(T entity) {
        return em.merge(entity);
    }

    public void remove(Object entity) {
        em.remove(em.contains(entity) ? entity : em.merge(entity));
    }

    public <T extends OfferEntities.Base> Optional<T> find(Class<T> type, Long id) {
        return Optional.ofNullable(em.find(type, id));
    }

    /** Workspace-owned entity, or empty when it belongs to another workspace. */
    public <T extends OfferEntities.Base> Optional<T> owned(Class<T> type, Long id, String workspace) {
        return find(type, id).filter(e -> workspace.equals(workspaceOf(e)));
    }

    public <T> List<T> byWorkspace(Class<T> type, String workspace) {
        return em.createQuery("select e from " + name(type) + " e where e.workspaceId = :ws order by e.createdAt desc", type)
                .setParameter("ws", workspace).getResultList();
    }

    public <T> List<T> byOffer(Class<T> type, Long offerId) {
        String order = type == OfferEntities.PayItem.class || type == OfferEntities.Benefit.class ? " order by e.position" : "";
        return em.createQuery("select e from " + name(type) + " e where e.offerId = :id" + order, type)
                .setParameter("id", offerId).getResultList();
    }

    public void deleteByOffer(Class<?> type, Long offerId) {
        em.createQuery("delete from " + name(type) + " e where e.offerId = :id").setParameter("id", offerId).executeUpdate();
        em.flush();
    }

    public <T> List<T> all(Class<T> type) {
        return em.createQuery("select e from " + name(type) + " e", type).getResultList();
    }

    public Optional<OfferEntities.RuleVersion> ruleByCode(String code) {
        return em.createQuery("select r from CareerOfferRuleVersion r where r.code = :c", OfferEntities.RuleVersion.class)
                .setParameter("c", code).getResultStream().findFirst();
    }

    public List<OfferEntities.RuleSource> sourcesFor(String code) {
        return em.createQuery("select s from CareerOfferRuleSource s where s.ruleCode = :c order by s.createdAt", OfferEntities.RuleSource.class)
                .setParameter("c", code).getResultList();
    }

    public List<OfferEntities.FxSnapshot> fxVisibleTo(String workspace) {
        return em.createQuery("select f from CareerOfferFxSnapshot f where f.workspaceId is null or f.workspaceId = :ws order by f.asOf desc, f.createdAt desc",
                OfferEntities.FxSnapshot.class).setParameter("ws", workspace).getResultList();
    }

    private static String name(Class<?> type) {
        return type.getAnnotation(jakarta.persistence.Entity.class).name();
    }

    private static String workspaceOf(Object e) {
        return switch (e) {
            case OfferEntities.Offer o -> o.getWorkspaceId();
            case OfferEntities.Scenario s -> s.getWorkspaceId();
            case OfferEntities.WeightProfile w -> w.getWorkspaceId();
            case OfferEntities.Comparison c -> c.getWorkspaceId();
            case OfferEntities.SourceFile f -> f.getWorkspaceId();
            case OfferEntities.AiExtraction x -> x.getWorkspaceId();
            case OfferEntities.FxSnapshot f -> f.getWorkspaceId();
            default -> null;
        };
    }
}
