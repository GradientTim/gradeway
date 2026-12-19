/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.createTestGradeway
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.disposeTestGradeway
import dev.gradienttim.gradeway.driver.Driver
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.field.Field
import dev.gradienttim.gradeway.query.fields.PlayerFields
import dev.gradienttim.gradeway.query.option.OrderDirection
import dev.gradienttim.gradeway.query.option.WhereOperator
import dev.gradienttim.gradeway.utilities.result.getOrElse
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.util.*
import kotlin.test.*

abstract class ExposedQueryContract(databaseDriver: () -> Driver) {
    private val gradeway: CommonGradeway<TestPlatformConfig> = createTestGradeway(databaseDriver())
    private val ids = mutableMapOf<String, UUID>()
    private lateinit var roleId: UUID

    @BeforeTest
    fun setUp() {
        listOf("anna" to 10, "ben" to 20, "cleo" to 20, "dora" to 30).forEach { (name, weight) ->
            val id = UUID.randomUUID()
            gradeway.players.create(Actor.System, id, name) { this.weight = weight }.getOrElse { error(it.toString()) }
            ids[name] = id
        }

        val role = gradeway.roles.create(Actor.System, "role").getOrElse { error(it.toString()) }
        roleId = role.id
        transaction(gradeway.database) {
            PlayersTable.update({ PlayersTable.name eq "anna" }) { it[primaryRoleId] = role.id }
        }
    }

    @AfterTest
    fun tearDown() {
        gradeway.disposeTestGradeway()
    }

    private fun createPlayer(name: String) {
        gradeway.players.create(Actor.System, UUID.randomUUID(), name).getOrElse { error(it.toString()) }
    }

    private fun query(): Query<PlayerEntity> = gradeway.players.query()

    private fun Query<PlayerEntity>.names(): List<String> = items().join().map { it.name }

    private fun namesWhere(operator: WhereOperator, weight: Int): List<String> =
        query().where(PlayerFields.weight, operator, weight).orderBy(PlayerFields.name).names()

    @Test
    fun `where and whereNot compare values`() {
        assertEquals(listOf("ben"), query().where(PlayerFields.name, "ben").names())
        assertEquals(
            listOf("anna", "cleo", "dora"),
            query().whereNot(PlayerFields.name, "ben").orderBy(PlayerFields.name).names(),
        )
    }

    @Test
    fun `ids and references are matched by plain uuid`() {
        assertEquals(listOf("ben"), query().where(PlayerFields.id, ids.getValue("ben")).names())
        assertEquals(listOf("anna"), query().where(PlayerFields.primaryRoleId, roleId).names())
        assertEquals(
            listOf("anna", "dora"),
            query().whereIn(PlayerFields.id, listOf(ids.getValue("anna"), ids.getValue("dora")))
                .orderBy(PlayerFields.name)
                .names(),
        )
    }

    @Test
    fun `where supports every operator`() {
        assertEquals(listOf("ben", "cleo"), namesWhere(WhereOperator.EQUALS, 20))
        assertEquals(listOf("anna", "dora"), namesWhere(WhereOperator.NOT_EQUALS, 20))
        assertEquals(listOf("anna"), namesWhere(WhereOperator.LESS_THAN, 20))
        assertEquals(listOf("anna", "ben", "cleo"), namesWhere(WhereOperator.LESS_THAN_OR_EQUALS, 20))
        assertEquals(listOf("dora"), namesWhere(WhereOperator.GREATER_THAN, 20))
        assertEquals(listOf("ben", "cleo", "dora"), namesWhere(WhereOperator.GREATER_THAN_OR_EQUALS, 20))
    }

    @Test
    fun `where compares timestamps`() {
        val future = Instant.now().plusSeconds(3600)

        assertEquals(4, query().where(PlayerFields.createdAt, WhereOperator.LESS_THAN, future).count().join())
        assertEquals(0, query().where(PlayerFields.createdAt, WhereOperator.GREATER_THAN, future).count().join())
    }

    @Test
    fun `whereIn and whereNotIn handle empty collections`() {
        assertEquals(emptyList(), query().whereIn(PlayerFields.name, emptyList()).names())
        assertEquals(4, query().whereNotIn(PlayerFields.name, emptyList()).count().join())
        assertEquals(
            listOf("cleo", "dora"),
            query().whereNotIn(PlayerFields.name, listOf("anna", "ben")).orderBy(PlayerFields.name).names(),
        )
    }

    @Test
    fun `whereNull and whereNotNull check for null`() {
        assertEquals(3, query().whereNull(PlayerFields.primaryRoleId).count().join())
        assertEquals(listOf("anna"), query().whereNotNull(PlayerFields.primaryRoleId).names())
    }

    @Test
    fun `comparison helpers match the operators`() {
        val ordered = query().orderBy(PlayerFields.name)

        assertEquals(listOf("dora"), ordered.whereGreaterThan(PlayerFields.weight, 20).names())
        assertEquals(listOf("anna"), ordered.whereLessThan(PlayerFields.weight, 20).names())
        assertEquals(listOf("anna", "ben", "cleo"), ordered.whereBetween(PlayerFields.weight, 10, 20).names())
        assertEquals(emptyList(), ordered.whereBetween(PlayerFields.weight, 20, 10).names())
    }

    @Test
    fun `whereBetween compares timestamps`() {
        val now = Instant.now()
        val recent = query().whereBetween(PlayerFields.createdAt, now.minusSeconds(3600), now.plusSeconds(3600))

        assertEquals(4, recent.count().join())
    }

    @Test
    fun `text filters ignore case`() {
        createPlayer("Annabel")
        val ordered = query().orderBy(PlayerFields.weight, OrderDirection.DESCENDING)

        assertEquals(listOf("anna"), ordered.whereEqualsIgnoreCase(PlayerFields.name, "ANNA").names())
        assertEquals(listOf("Annabel"), ordered.whereEqualsIgnoreCase(PlayerFields.name, "annabel").names())
        assertEquals(listOf("anna", "Annabel"), ordered.whereStartsWith(PlayerFields.name, "aNN").names())
        assertEquals(listOf("dora", "anna"), ordered.whereEndsWith(PlayerFields.name, "A").names())
        assertEquals(listOf("ben", "Annabel"), ordered.whereContains(PlayerFields.name, "BE").names())
        assertEquals(5, ordered.whereContains(PlayerFields.name, "").count().join())
    }

    @Test
    fun `text filters match special characters literally`() {
        val names = listOf("a%b", "a_b", "a[b]", "a!b", "a\\b", "a'b")
        names.forEach { createPlayer(it) }

        names.forEach { name ->
            assertEquals(listOf(name), query().whereEqualsIgnoreCase(PlayerFields.name, name).names())
            assertEquals(listOf(name), query().whereStartsWith(PlayerFields.name, name.take(2)).names())
            assertEquals(listOf(name), query().whereEndsWith(PlayerFields.name, name.drop(1)).names())
            assertEquals(listOf(name), query().whereContains(PlayerFields.name, name.substring(1, 2)).names())
        }
    }

    @Test
    fun `whereAny matches if one filter of the group does`() {
        val ordered = query().orderBy(PlayerFields.name)
        val lightOrDora = ordered.whereAny { group ->
            group.whereLessThan(PlayerFields.weight, 20).where(PlayerFields.name, "dora")
        }

        assertEquals(listOf("anna", "dora"), lightOrDora.names())
        assertEquals(listOf("dora"), lightOrDora.whereNull(PlayerFields.primaryRoleId).names())
        assertEquals(
            listOf("anna", "dora"),
            ordered.whereAny { group ->
                group.whereNotNull(PlayerFields.primaryRoleId).whereBetween(PlayerFields.weight, 25, 35)
            }.names(),
        )
    }

    @Test
    fun `whereAny groups can be combined nested and empty`() {
        val ordered = query().orderBy(PlayerFields.name)

        assertEquals(
            listOf("ben"),
            ordered
                .whereAny { it.where(PlayerFields.name, "anna").where(PlayerFields.name, "ben") }
                .whereAny { it.where(PlayerFields.name, "ben").where(PlayerFields.name, "cleo") }
                .names(),
        )
        assertEquals(
            listOf("anna", "ben", "cleo"),
            ordered.whereAny { group ->
                group.where(PlayerFields.name, "anna").whereAny { nested ->
                    nested.where(PlayerFields.name, "ben").whereStartsWith(PlayerFields.name, "cl")
                }
            }.names(),
        )
        assertEquals(emptyList(), ordered.whereAny { it }.names())
    }

    @Test
    fun `orderByDescending reverses the order`() {
        assertEquals(listOf("dora", "cleo", "ben", "anna"), query().orderByDescending(PlayerFields.name).names())
    }

    @Test
    fun `filters are combined and orders applied in sequence`() {
        val heavy = query().where(PlayerFields.weight, WhereOperator.GREATER_THAN, 10)

        assertEquals(listOf("cleo"), heavy.where(PlayerFields.name, "cleo").names())
        assertEquals(
            listOf("dora", "ben", "cleo"),
            heavy.orderBy(PlayerFields.weight, OrderDirection.DESCENDING).orderBy(PlayerFields.name).names(),
        )
    }

    @Test
    fun `limit and offset select a page`() {
        val ordered = query().orderBy(PlayerFields.name)

        assertEquals(listOf("anna", "ben"), ordered.limit(2).names())
        assertEquals(listOf("cleo", "dora"), ordered.offset(2).names())
        assertEquals(listOf("ben", "cleo"), ordered.page(2, 1).names())
        assertEquals(emptyList(), ordered.offset(4).names())
    }

    @Test
    fun `paging over equal values returns every model once`() {
        val sameWeight = query().where(PlayerFields.weight, 20).orderBy(PlayerFields.weight).limit(1)

        assertEquals(setOf("ben", "cleo"), (sameWeight.names() + sameWeight.offset(1).names()).toSet())
    }

    @Test
    fun `first and last respect order and page`() {
        val ordered = query().orderBy(PlayerFields.name)

        assertEquals("anna", ordered.first().join()?.name)
        assertEquals("dora", ordered.last().join()?.name)
        assertEquals("ben", ordered.page(2, 1).first().join()?.name)
        assertEquals("cleo", ordered.page(2, 1).last().join()?.name)
        assertEquals("dora", ordered.page(10, 3).last().join()?.name)
        assertNull(ordered.offset(4).first().join())
        assertNull(ordered.offset(4).last().join())
    }

    @Test
    fun `first and last match the ends of an unordered query`() {
        val names = query().names()

        assertEquals(names.first(), query().first().join()?.name)
        assertEquals(names.last(), query().last().join()?.name)
    }

    @Test
    fun `count and exists respect the page`() {
        assertEquals(4, query().count().join())
        assertEquals(2, query().limit(2).count().join())
        assertEquals(1, query().page(2, 3).count().join())
        assertEquals(0, query().offset(9).count().join())
        assertTrue(query().exists().join())
        assertFalse(query().offset(4).exists().join())
        assertFalse(query().where(PlayerFields.name, "nobody").exists().join())
    }

    @Test
    fun `builder methods do not change the original query`() {
        val base = query()
        base.where(PlayerFields.name, "ben").limit(1)

        assertEquals(4, base.count().join())
    }

    @Test
    fun `invalid arguments are rejected`() {
        assertFailsWith<IllegalArgumentException> { query().limit(0) }
        assertFailsWith<IllegalArgumentException> { query().offset(-1) }
        assertFailsWith<IllegalArgumentException> { query().where(Field.Value("unknown"), "value") }
    }

    @Test
    fun `every player field can be queried`() {
        PlayerFields.fields.forEach { field ->
            assertEquals(4, query().orderBy(field).names().size, "Failed for field '${field.name}'")
        }
    }
}
