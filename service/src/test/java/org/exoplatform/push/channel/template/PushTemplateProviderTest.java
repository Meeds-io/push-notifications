/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package org.exoplatform.push.channel.template;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.api.notification.NotificationContext;
import org.exoplatform.commons.api.notification.model.ChannelKey;
import org.exoplatform.commons.api.notification.model.MessageInfo;
import org.exoplatform.commons.api.notification.model.NotificationInfo;
import org.exoplatform.commons.api.notification.model.PluginKey;
import org.exoplatform.commons.api.notification.plugin.NotificationPluginUtils;
import org.exoplatform.commons.api.notification.service.WebNotificationService;
import org.exoplatform.commons.api.notification.service.template.TemplateContext;
import org.exoplatform.commons.notification.template.TemplateUtils;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.TimeConvertUtils;
import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.model.Profile;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.service.LinkProvider;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.notification.LinkProviderUtils;
import org.exoplatform.social.notification.Utils;
import org.exoplatform.social.notification.plugin.ActivityCommentPlugin;
import org.exoplatform.social.notification.plugin.ActivityMentionPlugin;
import org.exoplatform.social.notification.plugin.ActivityReplyToCommentPlugin;
import org.exoplatform.social.notification.plugin.LikeCommentPlugin;
import org.exoplatform.social.notification.plugin.LikePlugin;
import org.exoplatform.social.notification.plugin.NewUserPlugin;
import org.exoplatform.social.notification.plugin.PostActivityPlugin;
import org.exoplatform.social.notification.plugin.PostActivitySpaceStreamPlugin;
import org.exoplatform.social.notification.plugin.RelationshipReceivedRequestPlugin;
import org.exoplatform.social.notification.plugin.RequestJoinSpacePlugin;
import org.exoplatform.social.notification.plugin.SocialNotificationUtils;
import org.exoplatform.social.notification.plugin.SpaceInvitationPlugin;

public class PushTemplateProviderTest {

  /**
   * The key the content transformer of social reads the recipient from. It is
   * spelled out here on purpose: the test pins the contract between the two
   * modules, not this module's own constant.
   */
  private static final String RECIPIENT_KEY = "RECIPIENT";

  private static final String RECIPIENT = "recipient";

  private static final String SENDER = "sender-user";

  private static final String POSTER = "poster-user";

  private static final String CHANNEL_ID = "PUSH_CHANNEL";

  private static final String LANGUAGE = "fr";

  private static final String RENDERED_BODY = "rendered-body";

  private final List<TemplateContext> renderedContexts = new ArrayList<>();

  private MockedStatic<NotificationPluginUtils> notificationPluginUtils;

  private MockedStatic<Utils> utils;

  private MockedStatic<TemplateUtils> templateUtils;

  private MockedStatic<CommonsUtils> commonsUtils;

  private MockedStatic<LinkProvider> linkProvider;

  private MockedStatic<LinkProviderUtils> linkProviderUtils;

  private MockedStatic<TimeConvertUtils> timeConvertUtils;

  @Before
  public void setUp() {
    notificationPluginUtils = mockStatic(NotificationPluginUtils.class);
    notificationPluginUtils.when(() -> NotificationPluginUtils.getLanguage(anyString())).thenReturn(LANGUAGE);
    utils = mockStatic(Utils.class);
    templateUtils = mockStatic(TemplateUtils.class);
    templateUtils.when(() -> TemplateUtils.processGroovy(any(TemplateContext.class))).thenAnswer(invocation -> {
      renderedContexts.add(invocation.getArgument(0));
      return RENDERED_BODY;
    });
    commonsUtils = mockStatic(CommonsUtils.class);
    linkProvider = mockStatic(LinkProvider.class);
    linkProviderUtils = mockStatic(LinkProviderUtils.class);
    timeConvertUtils = mockStatic(TimeConvertUtils.class);

    Profile profile = mock(Profile.class);
    Identity identity = mock(Identity.class);
    when(identity.getProfile()).thenReturn(profile);
    when(identity.getRemoteId()).thenReturn(POSTER);
    IdentityManager identityManager = mock(IdentityManager.class);
    when(identityManager.getIdentity(nullable(String.class), anyBoolean())).thenReturn(identity);
    when(identityManager.getOrCreateIdentity(nullable(String.class), nullable(String.class), anyBoolean())).thenReturn(identity);
    utils.when(Utils::getIdentityManager).thenReturn(identityManager);

    Space space = mock(Space.class);
    when(space.getId()).thenReturn("1");
    when(space.getPrettyName()).thenReturn("space");
    when(space.getDisplayName()).thenReturn("Space");
    when(space.getGroupId()).thenReturn("/spaces/space");
    SpaceService spaceService = mock(SpaceService.class);
    when(spaceService.getSpaceById(anyString())).thenReturn(space);
    when(spaceService.getSpaceByPrettyName(anyString())).thenReturn(space);
    utils.when(Utils::getSpaceService).thenReturn(spaceService);

    ActivityManager activityManager = mock(ActivityManager.class);
    ExoSocialActivity activity = activity("activity");
    ExoSocialActivity comment = activity("comment");
    ExoSocialActivity reply = activity("reply");
    when(activityManager.getActivity("activity")).thenReturn(activity);
    when(activityManager.getActivity("comment")).thenReturn(comment);
    when(activityManager.getActivity("reply")).thenReturn(reply);
    when(activityManager.isNotificationEnabled(any(ExoSocialActivity.class), anyString())).thenReturn(true);
    when(activityManager.getActivityTitle(any(ExoSocialActivity.class))).thenReturn("title");
    utils.when(Utils::getActivityManager).thenReturn(activityManager);
  }

  @After
  public void tearDown() {
    notificationPluginUtils.close();
    utils.close();
    templateUtils.close();
    commonsUtils.close();
    linkProvider.close();
    linkProviderUtils.close();
    timeConvertUtils.close();
  }

  @Test
  public void testGetTemplateBuilder() {
    PushTemplateProvider pushTemplateProvider = new PushTemplateProvider(new InitParams());
    assertNotNull(pushTemplateProvider.getTemplateBuilder());
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(ActivityCommentPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(ActivityReplyToCommentPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(ActivityMentionPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(LikePlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(LikeCommentPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(NewUserPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(PostActivityPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(PostActivitySpaceStreamPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(RelationshipReceivedRequestPlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(RequestJoinSpacePlugin.ID)));
    assertNotNull(pushTemplateProvider.getTemplateBuilder().get(PluginKey.key(SpaceInvitationPlugin.ID)));
  }

  @Test
  public void testActivityCommentNamesTheRecipient() {
    assertRecipientNamed(ActivityCommentPlugin.ID);
  }

  @Test
  public void testActivityReplyToCommentNamesTheRecipient() {
    assertRecipientNamed(ActivityReplyToCommentPlugin.ID);
  }

  @Test
  public void testActivityMentionNamesTheRecipient() {
    assertRecipientNamed(ActivityMentionPlugin.ID);
  }

  @Test
  public void testLikeNamesTheRecipient() {
    assertRecipientNamed(LikePlugin.ID);
  }

  @Test
  public void testLikeCommentNamesTheRecipient() {
    assertRecipientNamed(LikeCommentPlugin.ID);
  }

  @Test
  public void testNewUserNamesTheRecipient() {
    assertRecipientNamed(NewUserPlugin.ID);
  }

  @Test
  public void testPostActivityNamesTheRecipient() {
    assertRecipientNamed(PostActivityPlugin.ID);
  }

  @Test
  public void testPostActivitySpaceStreamNamesTheRecipient() {
    assertRecipientNamed(PostActivitySpaceStreamPlugin.ID);
  }

  @Test
  public void testRelationshipReceivedRequestNamesTheRecipient() {
    assertRecipientNamed(RelationshipReceivedRequestPlugin.ID);
  }

  @Test
  public void testRequestJoinSpaceNamesTheRecipient() {
    assertRecipientNamed(RequestJoinSpacePlugin.ID);
  }

  @Test
  public void testSpaceInvitationNamesTheRecipient() {
    assertRecipientNamed(SpaceInvitationPlugin.ID);
  }

  /**
   * Renders the push message of a notification of the given plugin and checks
   * the context its template is processed with: it names the notification's
   * receiver (never its sender nor the poster of the activity it concerns),
   * and still carries the push channel, the plugin and the receiver's language.
   */
  private void assertRecipientNamed(String pluginId) {
    TemplateContext templateContext = render(pluginId);
    assertEquals(pluginId + " must name the receiver of the notification", RECIPIENT, templateContext.get(RECIPIENT_KEY));
    assertEquals(pluginId, templateContext.getPluginId());
    assertEquals(LANGUAGE, templateContext.getLanguage());
    assertEquals(ChannelKey.key(CHANNEL_ID), templateContext.getChannelKey());
  }

  private TemplateContext render(String pluginId) {
    NotificationContext notificationContext = mock(NotificationContext.class);
    when(notificationContext.getNotificationInfo()).thenReturn(notification(pluginId));
    when(notificationContext.value(WebNotificationService.POPUP_OVER)).thenReturn(false);

    MessageInfo message = pushTemplateProvider().getTemplateBuilder().get(PluginKey.key(pluginId)).buildMessage(notificationContext);

    assertNotNull(pluginId + " builds no message", message);
    assertEquals(pluginId + " must reach its template, not fail before", RENDERED_BODY, message.getBody());
    assertEquals(1, renderedContexts.size());
    return renderedContexts.get(0);
  }

  private PushTemplateProvider pushTemplateProvider() {
    ValueParam channelId = new ValueParam();
    channelId.setName("channel-id");
    channelId.setValue(CHANNEL_ID);
    InitParams initParams = new InitParams();
    initParams.addParam(channelId);
    return new PushTemplateProvider(initParams);
  }

  private NotificationInfo notification(String pluginId) {
    NotificationInfo notification = NotificationInfo.instance().key(PluginKey.key(pluginId)).setId("1");
    notification.setFrom(SENDER);
    notification.setTo(RECIPIENT);
    notification.with(SocialNotificationUtils.ACTIVITY_ID.getKey(), "activity");
    notification.with(SocialNotificationUtils.COMMENT_ID.getKey(), "comment");
    notification.with(SocialNotificationUtils.COMMENT_REPLY_ID.getKey(), "reply");
    notification.with(SocialNotificationUtils.REMOTE_ID.getKey(), POSTER);
    notification.with(SocialNotificationUtils.SPACE_ID.getKey(), "1");
    notification.with(SocialNotificationUtils.SENDER.getKey(), SENDER);
    notification.with("sender", POSTER);
    notification.with("request_from", POSTER);
    return notification;
  }

  private ExoSocialActivity activity(String id) {
    ExoSocialActivity activity = mock(ExoSocialActivity.class);
    when(activity.getId()).thenReturn(id);
    when(activity.getPosterId()).thenReturn(POSTER);
    when(activity.getStreamOwner()).thenReturn("space");
    when(activity.getType()).thenReturn("DEFAULT_ACTIVITY");
    return activity;
  }

}
