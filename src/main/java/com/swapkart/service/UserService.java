package com.swapkart.service;

import com.swapkart.dto.user.UpdateProfileRequest;
import com.swapkart.dto.user.UserProfileDto;
import com.swapkart.dto.user.UserPublicDto;
import com.swapkart.entity.User;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final ImageStorageService imageStorageService;
    private final DtoMapper dtoMapper;

    @Transactional(readOnly = true)
    public User getEntityById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    @Transactional(readOnly = true)
    public UserProfileDto getProfile(Long userId) {
        return dtoMapper.toUserProfile(getEntityById(userId));
    }

    @Transactional(readOnly = true)
    public UserPublicDto getPublicProfile(Long userId) {
        return dtoMapper.toUserPublic(getEntityById(userId));
    }

    @Transactional
    public UserProfileDto updateProfile(Long userId, UpdateProfileRequest request) {
        User user = getEntityById(userId);
        user.setFullName(request.getFullName().trim());
        user.setPhoneNumber(trimToNull(request.getPhoneNumber()));
        user.setBio(trimToNull(request.getBio()));
        user.setLocationName(trimToNull(request.getLocationName()));
        user.setCity(trimToNull(request.getCity()));
        user.setState(trimToNull(request.getState()));
        if (request.getLatitude() != null && request.getLongitude() != null) {
            user.setLatitude(request.getLatitude());
            user.setLongitude(request.getLongitude());
        }
        return dtoMapper.toUserProfile(userRepository.save(user));
    }

    @Transactional
    public UserProfileDto updateProfileImage(Long userId, MultipartFile file) {
        User user = getEntityById(userId);
        String oldPublicId = user.getProfileImagePublicId();
        ImageStorageService.StoredImage stored = imageStorageService.storeImage(file, "profiles");
        user.setProfileImageUrl(stored.url());
        user.setProfileImagePublicId(stored.publicId());
        userRepository.save(user);
        if (oldPublicId != null && !oldPublicId.isBlank()) {
            imageStorageService.deleteImage(oldPublicId);
        }
        return dtoMapper.toUserProfile(user);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
