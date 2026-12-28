/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway;

import dev.gradienttim.gradeway.attribute.Attribute;
import dev.gradienttim.gradeway.audit.Actor;
import dev.gradienttim.gradeway.audit.AuditFieldChange;
import dev.gradienttim.gradeway.audit.Target;
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity;
import dev.gradienttim.gradeway.event.Event;
import dev.gradienttim.gradeway.event.EventPriority;
import dev.gradienttim.gradeway.events.role.RoleCreateEvent;
import dev.gradienttim.gradeway.events.role.RoleCreatedEvent;
import dev.gradienttim.gradeway.managers.BackupManager;
import dev.gradienttim.gradeway.messaging.MessagingBroker;
import dev.gradienttim.gradeway.messaging.payloads.CacheFlushPayload;
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload;
import dev.gradienttim.gradeway.permission.PermissionState;
import dev.gradienttim.gradeway.query.fields.PlayerFields;
import dev.gradienttim.gradeway.query.fields.PlayerRoleFields;
import dev.gradienttim.gradeway.query.option.WhereOperator;
import dev.gradienttim.gradeway.services.RoleService;
import dev.gradienttim.gradeway.spec.GroupCreateSpec;
import dev.gradienttim.gradeway.spec.PlayerCreateSpec;
import dev.gradienttim.gradeway.spec.RoleCreateSpec;
import dev.gradienttim.gradeway.spec.TemplateCreateSpec;
import dev.gradienttim.gradeway.utilities.SemVer;
import dev.gradienttim.gradeway.utilities.TimeParser;
import kotlinx.serialization.json.JsonElementKt;
import kotlinx.serialization.json.JsonObject;
import net.kyori.adventure.key.Key;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uses the API the way a Java plugin does. A change that makes it awkward from Java usually stops this from compiling.
 */
class JavaApiTest {
    private static final Actor ACTOR = new Actor.Api("java-test");

    private final GradewayLifecycle<TestPlatformConfig> gradeway =
            TestGradewayKt.createTestGradeway(new TestDatabaseDriver());

    @AfterEach
    void tearDown() {
        gradeway.disable();
        gradeway.unload();
    }

    @Test
    void subscribesToEventsByClass() {
        List<String> createdNames = new ArrayList<>();
        gradeway.getEvents().subscribe(this, RoleCreatedEvent.class, event -> createdNames.add(event.getName()));

        gradeway.getRoles().create(ACTOR, "created");

        assertEquals(List.of("created"), createdNames);
    }

    @Test
    void cancelsEvents() {
        gradeway.getEvents().subscribe(this, RoleCreateEvent.class, EventPriority.HIGH, event ->
                event.setResult(Event.CancelledResult.Cancel.INSTANCE));

        var result = gradeway.getRoles().create(ACTOR, "cancelled");

        assertTrue(result.isFailure());
        assertSame(RoleService.CreateRoleError.Cancelled.INSTANCE, result.errorOrNull());
    }

    @Test
    void handlesResults() {
        List<String> handled = new ArrayList<>();

        var created = gradeway.getRoles().create(ACTOR, "role")
                .ifSuccess(role -> handled.add("success"))
                .ifFailure(error -> handled.add("unexpected failure"));
        var duplicate = gradeway.getRoles().create(ACTOR, "role")
                .ifSuccess(role -> handled.add("unexpected success"))
                .ifFailure(error -> handled.add("failure"));

        assertEquals(List.of("success", "failure"), handled);
        assertTrue(created.isSuccess());
        assertNotNull(created.getOrNull());
        assertNull(created.errorOrNull());
        assertTrue(duplicate.isFailure());
        assertNull(duplicate.getOrNull());
    }

    @Test
    void createsEntitiesWithoutBuilder() {
        assertTrue(gradeway.getRoles().create(ACTOR, "role").isSuccess());
        assertTrue(gradeway.getGroups().create(ACTOR, "group").isSuccess());
        assertTrue(gradeway.getPlayers().create(ACTOR, UUID.randomUUID(), "player").isSuccess());
        assertTrue(gradeway.getTracks().createTrack(ACTOR, "track").isSuccess());
        assertTrue(gradeway.getTemplates().createTemplate(ACTOR, "template").isSuccess());
        assertTrue(gradeway.getPermissions().createPermission(ACTOR, "java.permission").isSuccess());
    }

    @Test
    void createsEntitiesFromSpecs() {
        var roleSpec = new RoleCreateSpec("role");
        roleSpec.setWeight(10);
        roleSpec.setDefault(true);
        var role = gradeway.getRoles().create(ACTOR, roleSpec).getOrNull();
        assertNotNull(role);
        assertEquals(10, role.getWeight());
        assertTrue(role.isDefault());

        var groupSpec = new GroupCreateSpec("group");
        groupSpec.setDefaultWeight(20);
        var group = gradeway.getGroups().create(ACTOR, groupSpec).getOrNull();
        assertNotNull(group);
        assertEquals(20, group.getDefaultWeight());

        var playerSpec = new PlayerCreateSpec(UUID.randomUUID(), "player");
        playerSpec.setWeight(30);
        var player = gradeway.getPlayers().create(ACTOR, playerSpec).getOrNull();
        assertNotNull(player);
        assertEquals(playerSpec.getId(), player.getId());
        assertEquals(30, player.getWeight());

        var templateSpec = new TemplateCreateSpec("template");
        templateSpec.setAssignedTo(PermissionTemplateEntity.AssignedTo.ROLE);
        var template = gradeway.getTemplates().createTemplate(ACTOR, templateSpec).getOrNull();
        assertNotNull(template);
        assertEquals(templateSpec.getAssignedTo(), template.getAssignedTo());
    }

    @Test
    void omitsDefaultParameters() {
        var role = gradeway.getRoles().create(ACTOR, "role").getOrNull();
        var player = gradeway.getPlayers().create(ACTOR, UUID.randomUUID(), "player").getOrNull();
        assertNotNull(role);
        assertNotNull(player);

        assertTrue(gradeway.getRolePermissions().setPermission(ACTOR, role, "java.permission").isSuccess());
        assertTrue(gradeway.getPlayerPermissions().setPermission(ACTOR, player, "java.permission").isSuccess());
        assertTrue(gradeway.getPlayers().addRole(ACTOR, player, role).isSuccess());
        assertTrue(gradeway.getGroups().query().limit(5).items().join().isEmpty());
        assertTrue(player.getRoles().where(PlayerRoleFields.roleId, role.getId()).exists().join());
    }

    @Test
    void checksDeniedPermissions() {
        var role = gradeway.getRoles().create(ACTOR, "role").getOrNull();
        assertNotNull(role);
        assertTrue(gradeway.getRolePermissions().setPermission(ACTOR, role, "java.permission", false).isSuccess());

        assertSame(
            PermissionState.DENIED,
            gradeway.getRolePermissions().getEffectivePermissionState(role, "java.permission"));
        assertEquals(1, gradeway.getPermissions().explainRoleDenial(role, "java.permission").size());
    }

    @Test
    void setsTemporaryPermissions() {
        var player = gradeway.getPlayers().create(ACTOR, UUID.randomUUID(), "Temporary").getOrNull();
        var permissions = gradeway.getPlayerPermissions();
        var until = Instant.now().plusSeconds(60);

        assertTrue(permissions.setPermission(ACTOR, player, "java.permission", true, until).isSuccess());

        assertTrue(permissions.hasEffectivePermission(player, "java.permission"));
        assertNotNull(permissions.getPermissions(player).iterator().next().getUntilAt());
        assertEquals(Map.of(), permissions.removeExpiredPermissions(ACTOR).getOrNull());
    }

    @Test
    void clonesAndComparesRoles() {
        var role = gradeway.getRoles().create(ACTOR, "role").getOrNull();
        assertNotNull(role);
        assertTrue(gradeway.getRolePermissions().setPermission(ACTOR, role, "java.permission").isSuccess());

        var copy = gradeway.getRoles().clone(ACTOR, role, "copy").getOrNull();
        assertNotNull(copy);
        assertTrue(gradeway.getPermissions().diffRolePermissions(role, copy).isEmpty());
        assertTrue(gradeway.getRoles().diff(role, copy).isEmpty());

        assertTrue(gradeway.getRolePermissions().clearPermissions(ACTOR, copy).isSuccess());
        var diff = gradeway.getPermissions().diffRolePermissions(role, copy);
        assertEquals("java.permission", diff.getOnlyInFirst().getAllowed().getFirst().getValue());
        assertTrue(diff.getOnlyInSecond().isEmpty());
    }

    @Test
    void importsBackups() {
        var result = gradeway.getBackups().importBackup("missing.tar.gz");

        assertSame(BackupManager.ImportError.FileNotFound.INSTANCE, result.errorOrNull());
    }

    @Test
    void acceptsLambdasAsCallbacks() {
        AtomicInteger calls = new AtomicInteger();
        gradeway.getScheduler().runTask(calls::incrementAndGet);
        gradeway.getScheduler().runTaskLater(calls::incrementAndGet);
        gradeway.getScheduler().runTaskLater(1, TimeUnit.SECONDS, calls::incrementAndGet);
        gradeway.getScheduler().runTaskTimer(1, TimeUnit.SECONDS, calls::incrementAndGet);
        assertEquals(4, calls.get());

        List<String> timedOut = new ArrayList<>();
        gradeway.getConfirmations().request(UUID.randomUUID(), calls::incrementAndGet, timedOut::add);
        assertEquals(1, timedOut.size());

        List<MessagingPayload> payloads = new ArrayList<>();
        gradeway.getMessaging().subscribe(payloads::add);
        gradeway.getMessaging().publish(CacheFlushPayload.INSTANCE);
        assertEquals(List.of(CacheFlushPayload.INSTANCE), payloads);

        MessagingBroker.Handler handler = payload -> payload.length > 0;
        assertTrue(handler.handle(new byte[]{1}));
    }

    @Test
    void readsEnvironmentValues() {
        var environment = gradeway.getEnvironment();

        assertNull(environment.intOrNull("GRADEWAY_JAVA_TEST_MISSING"));
        assertNull(environment.longOrNull("GRADEWAY_JAVA_TEST_MISSING"));
        assertNull(environment.doubleOrNull("GRADEWAY_JAVA_TEST_MISSING"));
        assertNull(environment.booleanOrNull("GRADEWAY_JAVA_TEST_MISSING"));
    }

    @Test
    void callsStaticFactories() {
        Key key = Key.key("gradeway:java");
        assertEquals(true, Attribute.ofBoolean(key, true).getValue());
        assertEquals(1L, Attribute.ofLong(key, 1L).getValue());
        assertEquals(1.5, Attribute.ofDouble(key, 1.5).getValue());
        assertEquals(1.5F, Attribute.ofFloat(key, 1.5F).getValue());

        assertEquals(new SemVer(1, 2, 3), SemVer.parse("1.2.3"));
        assertEquals(Instant.EPOCH.plusSeconds(60), TimeParser.parseToInstant("1m", Instant.EPOCH));

        UUID roleId = UUID.randomUUID();
        assertEquals(new Target("role", roleId), Target.role(roleId));
    }

    @Test
    void queriesPlayers() {
        UUID playerId = UUID.randomUUID();
        gradeway.getPlayers().create(ACTOR, playerId, "player");
        gradeway.getPlayers().create(ACTOR, UUID.randomUUID(), "other");

        var player = gradeway.getPlayers().query()
                .where(PlayerFields.id, playerId)
                .where(PlayerFields.createdAt, WhereOperator.GREATER_THAN, Instant.EPOCH)
                .first()
                .join();
        var names = gradeway.getPlayers().query()
                .orderBy(PlayerFields.name)
                .items()
                .thenApply(players -> players.stream().map(entity -> entity.getName()).toList())
                .join();

        assertNotNull(player);
        assertEquals("player", player.getName());
        assertEquals(List.of("other", "player"), names);
    }

    @Test
    void filtersQueries() {
        var role = gradeway.getRoles().create(ACTOR, "role").getOrNull();
        var player = gradeway.getPlayers().create(ACTOR, UUID.randomUUID(), "player").getOrNull();
        assertNotNull(role);
        assertNotNull(player);
        assertTrue(gradeway.getPlayers().addRole(ACTOR, player, role).isSuccess());

        var activeRoles = player.getRoles()
                .whereAny(group -> group
                        .whereNull(PlayerRoleFields.untilAt)
                        .whereGreaterThan(PlayerRoleFields.untilAt, Instant.now()))
                .count()
                .join();
        var found = gradeway.getPlayers().query()
                .whereStartsWith(PlayerFields.name, "PLAY")
                .whereBetween(PlayerFields.createdAt, Instant.EPOCH, Instant.now().plusSeconds(60))
                .orderByDescending(PlayerFields.name)
                .exists()
                .join();

        assertEquals(1L, activeRoles);
        assertTrue(found);
    }

    @Test
    void cleansUpAuditLogs() {
        assertTrue(gradeway.getRoles().create(ACTOR, "role").isSuccess());

        var before = new JsonObject(Map.of("weight", JsonElementKt.JsonPrimitive(1)));
        var after = new JsonObject(Map.of("weight", JsonElementKt.JsonPrimitive(2)));

        assertEquals(1, gradeway.getLogs().deleteAuditLogsBefore(Instant.now().plusSeconds(60)).getOrNull());
        assertEquals(List.of(new AuditFieldChange("weight", "1", "2")), AuditFieldChange.between(before, after));
    }
}
