package com.amilingo.platform.module.pet.service;

import com.amilingo.platform.common.exceptions.ApiException;
import com.amilingo.platform.common.exceptions.CacheException;
import com.amilingo.platform.common.exceptions.CacheMissedException;
import com.amilingo.platform.component.abstracts.IPetService;
import com.amilingo.platform.component.caching.PetCache;
import com.amilingo.platform.module.pet.entity.pet.Pet;
import com.amilingo.platform.module.pet.repository.PetRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class PetService implements IPetService {
    private final PetCache petCache;
    private final PetRepository petRepository;

    public PetService(PetCache petCache, PetRepository petRepository) {
        this.petCache = petCache;
        this.petRepository = petRepository;
    }

    @Override
    @Transactional
    public void savePet(Pet pet) {
        try {
            petCache.cache(pet);
        } catch (CacheException e){
        } finally {
            petRepository.save(pet);
        }
    }

    @Transactional
    public void createPet(String name, Long id){
        if (petRepository.existsById(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Pet already exists");
        }
        savePet(Pet.builder()
                .name(name)
                .experience(0L)
                .level(0L)
                .stage(Pet.Stage.EGG)
                .mood(Pet.Mood.HAPPY)
                .lastFedAt(LocalDateTime.now())
                .id(id)
                .build());
    }

    /**
     * 获取当前用户宠物，不存在则创建默认宠物（手机号首登等链路不会经过注册建宠物流程）。
     * 名称需全局唯一（pets.name 有唯一约束），默认名携带 userId 兜底。
     */
    @Transactional
    public Pet getOrCreatePet(Long userId) {
        Pet pet = getPetById(userId);
        if (pet != null) {
            return pet;
        }
        try {
            createPet("Ami-" + userId, userId);
        } catch (ApiException e) {
            // 并发创建冲突：回查获胜方
        }
        return getPetById(userId);
    }

    @Override
    public Pet getPetById(Long id) {
        try {
            return petCache.getCachedById(id);
        } catch (CacheMissedException e) {
            Optional<Pet> userOpt = petRepository.findById(id);
            if (userOpt.isPresent()) {
                Pet pet = userOpt.get();
                petCache.cache(pet);
                return pet;
            }
        }
        return null;
    }

    /**
     * 尽力为用户宠物增加经验：宠物存在才处理，不存在/出错均静默跳过（不影响主业务链路）。
     * 依据新经验重新计算等级。
     */
    public void grantExperience(Long userId, long exp) {
        try {
            Pet pet = getPetById(userId);
            if (pet == null || exp <= 0) {
                return;
            }
            long newExp = pet.getExperience() + exp;
            pet.setExperience(newExp);
            // 每 500 经验升 1 级
            long newLevel = newExp / 500;
            pet.setLevel(newLevel);
            // 进化阶段随等级提升：Lv1 破壳，Lv5 成年，Lv20 传说
            pet.setStage(resolveStage(newLevel));
            petCache.cache(pet);
            petRepository.save(pet);
        } catch (Exception e) {
            // 降级：忽略宠物经验异常
        }
    }

    private Pet.Stage resolveStage(long level) {
        if (level >= 20) {
            return Pet.Stage.LEGEND;
        }
        if (level >= 5) {
            return Pet.Stage.ADULT;
        }
        if (level >= 1) {
            return Pet.Stage.BABY;
        }
        return Pet.Stage.EGG;
    }
}
