package com.roommateconnect.service;

import com.roommateconnect.entity.User;
import com.roommateconnect.entity.UserBlock;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.ConflictException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.UserBlockRepository;
import com.roommateconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BlockService {

    private final ActiveUserService activeUserService;
    private final UserRepository userRepository;
    private final UserBlockRepository blockRepository;

    @Transactional
    public void block(Long userId, Long targetId) {
        User me = activeUserService.loadActiveUser(userId);
        if (userId.equals(targetId)) {
            throw new BadRequestException("You cannot block yourself");
        }
        User target = userRepository.findById(targetId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        if (blockRepository.existsByBlockerIdAndBlockedId(userId, targetId)) {
            return;
        }

        UserBlock block = new UserBlock();
        block.setBlocker(me);
        block.setBlocked(target);
        try {
            blockRepository.saveAndFlush(block);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Block was saved at the same moment. Please try again");
        }
    }

    @Transactional
    public void unblock(Long userId, Long targetId) {
        activeUserService.loadActiveUser(userId);
        blockRepository.findByBlockerIdAndBlockedId(userId, targetId).ifPresent(blockRepository::delete);
    }
}