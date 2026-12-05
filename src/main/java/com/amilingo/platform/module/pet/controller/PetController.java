package com.amilingo.platform.module.pet.controller;

import com.amilingo.platform.common.annotation.RateLimit;
import com.amilingo.platform.common.config.security.SecurityUtil;
import com.amilingo.platform.common.dto.ApiResponse;
import com.amilingo.platform.common.dto.response.PetStatusDTO;
import com.amilingo.platform.module.pet.entity.pet.Pet;
import com.amilingo.platform.module.pet.service.PetService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/pets"})
public class PetController {

    /** 每次登录进入主界面签到的宠物经验值 */
    private static final long DAILY_VISIT_EXP = 10L;

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    /**
     * 当前用户宠物状态；尚无宠物（如手机号首登）时自动创建默认宠物。
     */
    @GetMapping("/status")
    public ApiResponse<PetStatusDTO> checkPetStatus() {
        Long id = SecurityUtil.getCurrentUserId();
        Pet pet = petService.getOrCreatePet(id);
        return ApiResponse.ok("ok", PetStatusDTO.fromPet(pet));
    }

    /**
     * 登录到访签到：为宠物增加 10 点经验并返回最新状态（前端据此播放升级粒子动画）。
     */
    @RateLimit(maxRequests = 10)
    @PostMapping("/visit")
    public ApiResponse<PetStatusDTO> visit() {
        Long id = SecurityUtil.getCurrentUserId();
        petService.getOrCreatePet(id);
        petService.grantExperience(id, DAILY_VISIT_EXP);
        Pet pet = petService.getPetById(id);
        return ApiResponse.ok("+" + DAILY_VISIT_EXP + " Experience", PetStatusDTO.fromPet(pet));
    }
}