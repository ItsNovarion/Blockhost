package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.GameServerEntity
import com.example.data.model.ServerLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GameServerDao {
    @Query("SELECT * FROM game_servers ORDER BY createdAt DESC")
    fun observeAllServers(): Flow<List<GameServerEntity>>

    @Query("SELECT * FROM game_servers WHERE id = :id")
    fun observeServerById(id: Long): Flow<GameServerEntity?>

    @Query("SELECT * FROM game_servers WHERE id = :id")
    suspend fun getServerById(id: Long): GameServerEntity?

    @Query("SELECT * FROM game_servers")
    suspend fun getAllServersOnce(): List<GameServerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServer(server: GameServerEntity): Long

    @Update
    suspend fun updateServer(server: GameServerEntity)

    @Query("UPDATE game_servers SET status = :status, lastStartedAt = :startedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, startedAt: Long)

    @Query("UPDATE game_servers SET localSocketReachable = :reachable, lastLatencyMs = :latencyMs WHERE id = :id")
    suspend fun updateProbe(id: Long, reachable: Boolean, latencyMs: Int)

    @Query("UPDATE game_servers SET frpcEnabled = :enabled WHERE id = :id")
    suspend fun updateFrpcEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM game_servers WHERE id = :id")
    suspend fun deleteServerById(id: Long)
}

@Dao
interface FrpcTunnelDao {
    @Query("SELECT * FROM frpc_tunnels ORDER BY createdAt DESC")
    fun observeAllTunnels(): Flow<List<FrpcTunnelEntity>>

    @Query("SELECT * FROM frpc_tunnels WHERE serverId = :serverId ORDER BY createdAt DESC")
    fun observeTunnelsForServer(serverId: Long): Flow<List<FrpcTunnelEntity>>

    @Query("SELECT * FROM frpc_tunnels WHERE serverId = :serverId LIMIT 1")
    suspend fun getTunnelForServer(serverId: Long): FrpcTunnelEntity?

    @Query("SELECT * FROM frpc_tunnels WHERE id = :id")
    suspend fun getTunnelById(id: Long): FrpcTunnelEntity?

    @Query("SELECT * FROM frpc_tunnels")
    suspend fun getAllTunnelsOnce(): List<FrpcTunnelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTunnel(tunnel: FrpcTunnelEntity): Long

    @Update
    suspend fun updateTunnel(tunnel: FrpcTunnelEntity)

    @Query(
        "UPDATE frpc_tunnels SET status = :status, lastLatencyMs = :latencyMs, " +
            "lastCheckedAt = :checkedAt, lastMessage = :message WHERE id = :id"
    )
    suspend fun updateTunnelStatus(
        id: Long,
        status: String,
        latencyMs: Int,
        checkedAt: Long,
        message: String,
    )

    @Query("DELETE FROM frpc_tunnels WHERE id = :id")
    suspend fun deleteTunnelById(id: Long)

    @Query("DELETE FROM frpc_tunnels WHERE serverId = :serverId")
    suspend fun deleteTunnelsForServer(serverId: Long)
}

@Dao
interface ServerLogDao {
    @Query("SELECT * FROM server_logs WHERE serverId = :serverId ORDER BY timestamp DESC, id DESC LIMIT 250")
    fun observeLogsForServer(serverId: Long): Flow<List<ServerLogEntity>>

    @Query("SELECT * FROM server_logs ORDER BY timestamp DESC, id DESC LIMIT 40")
    fun observeRecentLogs(): Flow<List<ServerLogEntity>>

    @Insert
    suspend fun insertLog(log: ServerLogEntity): Long

    @Query("DELETE FROM server_logs WHERE serverId = :serverId")
    suspend fun clearLogsForServer(serverId: Long)

    @Query("DELETE FROM server_logs WHERE id NOT IN (SELECT id FROM server_logs WHERE serverId = :serverId ORDER BY timestamp DESC, id DESC LIMIT 250) AND serverId = :serverId")
    suspend fun trimLogsForServer(serverId: Long)
}
