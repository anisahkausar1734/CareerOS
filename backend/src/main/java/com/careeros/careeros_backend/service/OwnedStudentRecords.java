package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;

/** Reviewed private single-record scope. New rows bind immutable owner; a
 * preexisting account may access still-unbound legacy rows, never another ID.
 * No historical record is claimed/adopted here; this is not a transaction fence. */
public final class OwnedStudentRecords {
    private OwnedStudentRecords(){}
    public static Optional<StudentProfile> profile(StudentProfileRepository repository,String email){
        var owner=OwnerScope.require(email);
        var exact=repository.findByEmailAndOwnerAccountId(owner.email(),owner.accountId())
            .filter(p->owner.email().equals(p.getEmail())&&owner.accountId().equals(p.getOwnerAccountId()));
        if(exact.isPresent()||!owner.legacyUnboundAllowed())return exact;
        return repository.findByEmailAndOwnerAccountId(owner.email(),null)
            .filter(p->owner.email().equals(p.getEmail())&&p.getOwnerAccountId()==null);
    }
    public static Optional<Resume> resume(ResumeRepository repository,String email){
        var owner=OwnerScope.require(email);
        var exact=repository.findByEmailAndOwnerAccountId(owner.email(),owner.accountId())
            .filter(r->owner.email().equals(r.getEmail())&&owner.accountId().equals(r.getOwnerAccountId()));
        if(exact.isPresent()||!owner.legacyUnboundAllowed())return exact;
        return repository.findByEmailAndOwnerAccountId(owner.email(),null)
            .filter(r->owner.email().equals(r.getEmail())&&r.getOwnerAccountId()==null);
    }
    public static boolean hasResume(ResumeRepository repository,String email){
        var owner=OwnerScope.require(email);
        return repository.existsByEmailAndOwnerAccountIdAndPdfBytesIsNotNull(owner.email(),owner.accountId())
            ||(owner.legacyUnboundAllowed()&&repository.existsByEmailAndOwnerAccountIdAndPdfBytesIsNotNull(owner.email(),null));
    }
    public static Criteria criteria(String email){return criteria(OwnerScope.require(email));}
    public static Criteria criteria(OwnerScope.Identity owner){
        Criteria scoped=Criteria.where("email").is(owner.email());
        if(!owner.legacyUnboundAllowed())return scoped.and("ownerAccountId").is(owner.accountId());
        return new Criteria().andOperator(scoped,new Criteria().orOperator(
            Criteria.where("ownerAccountId").is(owner.accountId()),Criteria.where("ownerAccountId").is(null)));
    }
    /** Do not upsert, change ownership, or use broad email-only writes. */
    public static Query exactRow(String email,String rowId,String rowOwner){
        var owner=OwnerScope.require(email);
        if(rowId==null||rowId.isBlank()||!owner.canAccess(rowOwner))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Private record not found");
        return Query.query(Criteria.where("_id").is(rowId).and("email").is(owner.email()).and("ownerAccountId").is(rowOwner));
    }
    public static ResponseStatusException conflict(){
        return new ResponseStatusException(HttpStatus.CONFLICT,"Private record changed. Refresh and try again.");
    }
}
