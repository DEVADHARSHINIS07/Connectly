package com.connectly.connectly.service;

import com.connectly.connectly.dto.*;
import com.connectly.connectly.entity.*;
import com.connectly.connectly.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class PrivacyService {
 private final UserRepository users; private final UserBlockRepository blocks;
 private final UserPrivacySettingsRepository privacy; private final NotificationPreferenceRepository notifications;
 public PrivacyService(UserRepository users, UserBlockRepository blocks, UserPrivacySettingsRepository privacy, NotificationPreferenceRepository notifications){this.users=users;this.blocks=blocks;this.privacy=privacy;this.notifications=notifications;}
 private User user(String email){return users.findByEmail(email).orElseThrow(()->new IllegalArgumentException("User not found"));}
 public boolean isBlocked(Long a, Long b){return blocks.existsByBlocker_IdAndBlocked_Id(a,b)||blocks.existsByBlocker_IdAndBlocked_Id(b,a);}
 public boolean isBlockedByEmail(String email, Long targetId){User me=user(email);return isBlocked(me.getId(),targetId);}
 @Transactional public void block(String email, Long targetId){User me=user(email); User target=users.findById(targetId).orElseThrow(()->new IllegalArgumentException("User not found")); if(me.getId().equals(targetId))throw new IllegalArgumentException("You cannot block yourself"); if(!blocks.existsByBlocker_IdAndBlocked_Id(me.getId(),targetId)){UserBlock block=new UserBlock();block.setBlocker(me);block.setBlocked(target);blocks.save(block);}}
 @Transactional public void unblock(String email, Long targetId){User me=user(email); blocks.findByBlocker_IdAndBlocked_Id(me.getId(),targetId).ifPresent(blocks::delete);}
 @Transactional(readOnly=true) public List<BlockedUserResponse> getBlocked(String email){User me=user(email);return blocks.findByBlocker_Id(me.getId()).stream().map(b->new BlockedUserResponse(b.getBlocked().getId(),b.getBlocked().getName(),b.getBlocked().getConnectId(),b.getCreatedAt())).toList();}
 @Transactional(readOnly=true) public PrivacySettingsResponse getPrivacy(String email){User me=user(email);return privacy.findByUser_Id(me.getId()).map(p->new PrivacySettingsResponse(p.getOnlineVisibility(),p.getLastSeenVisibility())).orElse(new PrivacySettingsResponse("EVERYONE","EVERYONE"));}
 @Transactional public PrivacySettingsResponse updatePrivacy(String email, PrivacySettingsRequest request){if(request==null)throw new IllegalArgumentException("Privacy settings are required");User me=user(email);String online=validVisibility(request.onlineVisibility());String last=validVisibility(request.lastSeenVisibility());UserPrivacySettings p=privacy.findByUser_Id(me.getId()).orElseGet(()->{UserPrivacySettings x=new UserPrivacySettings();x.setUser(me);return x;});p.setOnlineVisibility(online);p.setLastSeenVisibility(last);privacy.save(p);return new PrivacySettingsResponse(online,last);}
 private String validVisibility(String v){String x=v==null?"EVERYONE":v.trim().toUpperCase();if(!x.equals("EVERYONE")&&!x.equals("NOBODY"))throw new IllegalArgumentException("Visibility must be EVERYONE or NOBODY");return x;}
 @Transactional(readOnly=true) public NotificationPreferencesResponse getNotifications(String email){User me=user(email);return notifications.findByUser_Id(me.getId()).map(p->new NotificationPreferencesResponse(p.isMessageNotifications(),p.isBrowserNotifications(),p.isSoundEnabled())).orElse(new NotificationPreferencesResponse(true,true,true));}
 @Transactional public NotificationPreferencesResponse updateNotifications(String email, NotificationPreferencesRequest request){if(request==null)throw new IllegalArgumentException("Notification preferences are required");User me=user(email);NotificationPreference p=notifications.findByUser_Id(me.getId()).orElseGet(()->{NotificationPreference x=new NotificationPreference();x.setUser(me);return x;});if(request.messageNotifications()!=null)p.setMessageNotifications(request.messageNotifications());if(request.browserNotifications()!=null)p.setBrowserNotifications(request.browserNotifications());if(request.soundEnabled()!=null)p.setSoundEnabled(request.soundEnabled());notifications.save(p);return new NotificationPreferencesResponse(p.isMessageNotifications(),p.isBrowserNotifications(),p.isSoundEnabled());}
 public boolean canSeeOnline(Long targetUserId){return privacy.findByUser_Id(targetUserId).map(p->p.getOnlineVisibility().equals("EVERYONE")).orElse(true);}
 public boolean canSeeLastSeen(Long targetUserId){return privacy.findByUser_Id(targetUserId).map(p->p.getLastSeenVisibility().equals("EVERYONE")).orElse(true);}
}
