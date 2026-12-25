package app.octocon.app.ui.model.interfaces

import app.octocon.app.api.APIState
import app.octocon.app.api.ChannelMessage
import app.octocon.app.api.FriendRequests
import app.octocon.app.api.KeyResponse
import app.octocon.app.api.LinkTokenResponse
import app.octocon.app.api.PhoenixSocketSession
import app.octocon.app.api.SocketAdapterResponse
import app.octocon.app.api.buildEndpointPayload
import app.octocon.app.api.clusterFrontData
import app.octocon.app.api.connectToPhoenixChannel
import app.octocon.app.api.model.APIError
import app.octocon.app.api.model.APIResponse
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.contentOrNull
import app.octocon.app.api.model.BareAlter
import app.octocon.app.api.model.AlterJournalEntry
import app.octocon.app.api.model.CollatedFriendData
import app.octocon.app.api.model.CollatedFriendDataRaw
import app.octocon.app.api.model.CustomField
import app.octocon.app.api.model.CustomFieldType
import app.octocon.app.api.model.FriendRequest
import app.octocon.app.api.model.FriendshipContainer
import app.octocon.app.api.model.FriendshipLevel
import app.octocon.app.api.model.GlobalJournalEntry
import app.octocon.app.api.model.MyAlter
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.api.model.MyFront
import app.octocon.app.api.model.MyFrontItem
import app.octocon.app.api.model.MySystem
import app.octocon.app.api.model.MyTag
import app.octocon.app.api.model.Poll
import app.octocon.app.api.model.PollType
import app.octocon.app.api.model.SocketInitResponse
import app.octocon.app.api.parseAmbiguousID
import app.octocon.app.api.toState
import app.octocon.app.ui.compose.screens.main.hometabs.FrontHistoryItem
import app.octocon.app.utils.MonotonicAlterIdSequence
import app.octocon.app.utils.MonthYearPair
import app.octocon.app.utils.PlatformUtilities
import app.octocon.app.utils.DebugTestDataFactory
import app.octocon.app.utils.globalSerializer
import app.octocon.app.utils.ioDispatcher
import app.octocon.app.utils.monthDays
import app.octocon.app.utils.platformLog
import app.octocon.app.utils.sortedLocaleAware
import com.arkivanov.essenty.instancekeeper.InstanceKeeper
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpMethod.Companion.Delete
import io.ktor.http.HttpMethod.Companion.Get
import io.ktor.http.HttpMethod.Companion.Post
import io.ktor.http.HttpMethod.Companion.Put
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Instant

interface ApiInterface {
  val avatarScope: CoroutineScope
  val token: StateFlow<String>
  var firebaseMessagingToken: String?
  val initComplete: StateFlow<Boolean>
  val eventFlow: Flow<ChannelMessage>
  val errorFlow: Flow<APIError>
  val systemMe: StateFlow<APIState<MySystem>>
  val alters: StateFlow<APIState<List<MyAlter>>>
  val loadedAlters: StateFlow<Map<Int, APIState<MyAlter>>>
  val tags: StateFlow<APIState<List<MyTag>>>
  val globalJournals: StateFlow<APIState<List<GlobalJournalEntry>>>
  val alterJournals: StateFlow<Map<Int, List<AlterJournalEntry>>>
  val polls: StateFlow<APIState<List<Poll>>>
  val fronts: StateFlow<APIState<List<MyFrontItem>>>
  val frontHistory: StateFlow<Map<MonthYearPair, APIState<List<Pair<Triple<Int, Month, Int>, MutableList<FrontHistoryItem>>>>>>
  val friends: StateFlow<APIState<List<FriendshipContainer>>>
  val friendDataMap: StateFlow<Map<String, APIState<CollatedFriendData>>>
  val friendRequests: StateFlow<APIState<FriendRequests>>
  val encryptionIsInitializing: StateFlow<Boolean>

  fun loadClient(initialToken: String, settingsInterface: SettingsInterface): Job
  fun logOut(soft: Boolean = true)

  /* --------------- ENCRYPTION --------------- */
  suspend fun generateRecoveryCode(): Pair<String, String>
  fun setupEncryption(recoveryCodeJWE: String, settingsInterface: SettingsInterface)
  fun resetEncryption()
  fun recoverEncryption(recoveryCode: String, settingsInterface: SettingsInterface, onFailure: (error: String) -> Unit)
  /* --------------- RESOURCES --------------- */
  fun reloadAlters(pushLoadingState: Boolean = true): Job
  fun reloadTags(pushLoadingState: Boolean = true): Job
  fun reloadFronts(pushLoadingState: Boolean = true): Job
  fun loadFrontHistory(
    monthYearPair: MonthYearPair,
    force: Boolean = false,
    pushLoadingState: Boolean = true,
    successCallback: (() -> Unit)? = null
  )
  fun reloadFriends(pushLoadingState: Boolean = true): Job
  fun reloadFriendRequests(pushLoadingState: Boolean = true): Job
  fun reloadGlobalJournals(pushLoadingState: Boolean = true): Job
  fun loadAlterJournals(alterID: Int)
  fun reloadPolls(pushLoadingState: Boolean = true): Job

  /* --------------- API --------------- */

  /* --------------- ALTERS --------------- */
  fun createAlter(name: String)
  fun deleteAlter(alterID: Int)
  fun loadAlter(alterID: Int)
  fun setAlterPinned(alterID: Int, pinned: Boolean)
  fun setAlterAvatar(alterID: Int, bytes: ByteArray, fileName: String, onComplete: (Boolean) -> Unit = {}): Any
  fun setAlterAvatarFromImage(alterID: Int, prepareBytes: suspend () -> ByteArray, fileName: String, onComplete: (Boolean) -> Unit = {})
  suspend fun setLocalAvatarForDebug(alterID: Int, bytes: ByteArray): Boolean
  suspend fun restoreLocalAvatarUrls(urls: Map<Int, String?>)
  suspend fun debugGenerateAlters(count: Int): Int
  suspend fun debugGenerateFrontHistory(days: Int): Int
  suspend fun debugGenerateMoodHistory(days: Int): Int
  suspend fun debugGenerateMealHistory(days: Int): Int
  suspend fun debugClearStatisticsHistory(): Int
  suspend fun debugReloadLocalData(): String
  suspend fun debugClearGeneratedData(): Int
  fun removeAlterAvatar(alterID: Int)

  /* --------------- FRIENDS --------------- */
  fun sendFriendRequest(friendID: String)
  fun cancelFriendRequest(friendID: String)
  fun acceptFriendRequest(friendID: String)
  fun rejectFriendRequest(friendID: String)
  fun removeFriend(friendID: String)
  fun loadFriend(friendID: String)
  fun trustFriend(friendID: String)
  fun untrustFriend(friendID: String)

  /* --------------- FRONTS --------------- */
  fun endFront(alterID: Int)
  fun startFront(alterID: Int)
  fun setFront(alterID: Int)
  fun setPrimaryFront(alterID: Int?)
  fun editFrontComment(frontID: String, comment: String)
  fun deleteFront(frontID: String)

  /* --------------- GLOBAL JOURNALS --------------- */
  fun createGlobalJournalEntry(title: String)
  fun updateLocalGlobalJournalEntry(entry: GlobalJournalEntry)
  suspend fun flushLocalGlobalJournals()
  fun refreshLocalGlobalJournals()
  fun updateLocalAlterJournalEntry(alterID: Int, entry: AlterJournalEntry)
  fun deleteGlobalJournalEntry(entryID: String)
  fun lockGlobalJournalEntry(entryID: String)
  fun unlockGlobalJournalEntry(entryID: String)
  fun pinGlobalJournalEntry(entryID: String)
  fun unpinGlobalJournalEntry(entryID: String)

  /* --------------- ALTER JOURNALS --------------- */
  fun createAlterJournalEntry(alterID: Int, title: String)
  fun deleteAlterJournalEntry(entryID: String)
  fun attachAlterToGlobalJournalEntry(entryID: String, alterID: Int)
  fun detachAlterFromGlobalJournalEntry(entryID: String, alterID: Int)
  fun lockAlterJournalEntry(entryID: String)
  fun unlockAlterJournalEntry(entryID: String)
  fun pinAlterJournalEntry(entryID: String)
  fun unpinAlterJournalEntry(entryID: String)

  /* --------------- TAGS --------------- */
  fun createTag(name: String)
  fun createTag(name: String, parentTagID: String)
  fun deleteTag(tagID: String)
  fun attachAlterToTag(tagID: String, alterID: Int)
  fun detachAlterFromTag(tagID: String, alterID: Int)
  fun setParentTagID(tagID: String, parentTagID: String)
  fun removeParentTagID(tagID: String)

  /* --------------- POLLS --------------- */
  fun createPoll(title: String, type: PollType, timeEnd: Instant?)
  fun deletePoll(pollID: String)

  /* --------------- CUSTOM FIELDS --------------- */
  fun createCustomField(name: String, type: CustomFieldType)
  fun deleteCustomField(id: String)
  fun editCustomField(id: String, field: CustomField)
  fun relocateCustomField(id: String, index: Int)

  /* --------------- SETTINGS --------------- */
  fun provideFirebaseMessagingToken(token: String)
  fun updatePushNotificationToken()
  fun invalidatePushNotificationToken()

  fun tryLinkDiscord(openUri: (String) -> Unit)
  fun tryUnlinkDiscord()
  fun tryLinkGoogle(openUri: (String) -> Unit)
  fun tryUnlinkEmail()
  fun tryLinkApple(openUri: (String) -> Unit)
  fun tryUnlinkApple()

  fun updateLocalSystemId(id: String)
  fun updateUsername(username: String)
  fun updateDescription(description: String?)
  fun setSystemAvatar(bytes: ByteArray, fileName: String, onComplete: (Boolean) -> Unit = {})
  fun setSystemAvatarFromImage(prepareBytes: suspend () -> ByteArray, fileName: String, onComplete: (Boolean) -> Unit = {})
  fun cancelPendingSystemAvatarUpdate()
  fun removeSystemAvatar()

  fun importPluralKitJson(json: String)
  fun importSP(spToken: String)
  fun importPK(pkToken: String)

  fun deleteAccount()
  fun wipeAlters()
}

internal class ApiInterfaceImpl(
  val coroutineScope: CoroutineScope,
  val platformUtilities: PlatformUtilities
) : ApiInterface, InstanceKeeper.Instance {
  override val avatarScope: CoroutineScope get() = coroutineScope

  private fun nextAlterId(): Int {
    val id = alterIdSequence.next()
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        runCatching {
          platformUtilities.writeLocalData("octocon-local-last-alter-id.json", alterIdSequence.lastIssued.toString())
        }.onFailure { platformLog("Failed to persist last alter ID: ${it.message}") }
      }
    }
    return id
  }

  /* --------------- STATE --------------- */

  override val token = MutableStateFlow("")

  override var firebaseMessagingToken: String? = null

  var socketSession: PhoenixSocketSession? = null

  private val localWriteMutex = Mutex()
  private val avatarWriteMutex = Mutex()
  private var systemAvatarRequestId = 0L
  private val alterAvatarRequestIds = MutableStateFlow<Map<Int, Long>>(emptyMap())
  private var localFrontSequence = 0L
  private var alterIdSequence = MonotonicAlterIdSequence()
  private var localAltersPersistJob: Job? = null

  // Serialize startup requests: RootComponent and RootScreen may request the same load.
  private val clientLoadMutex = Mutex()

  private val _initComplete = MutableStateFlow(false)
  override val initComplete: StateFlow<Boolean> = _initComplete

  private val _eventFlow: MutableSharedFlow<ChannelMessage> = MutableSharedFlow()
  override val eventFlow: Flow<ChannelMessage> = _eventFlow

  @Suppress("PropertyName")
  val _errorFlow: MutableSharedFlow<APIError> = MutableSharedFlow()
  override val errorFlow: Flow<APIError> = _errorFlow

  private val _systemMe = MutableStateFlow<APIState<MySystem>>(APIState.Loading())
  override val systemMe: StateFlow<APIState<MySystem>> = _systemMe

  private val _alters = MutableStateFlow<APIState<List<MyAlter>>>(APIState.Loading())
  override val alters: StateFlow<APIState<List<MyAlter>>> = _alters

  private val _loadedAlters = MutableStateFlow<Map<Int, APIState<MyAlter>>>(hashMapOf())
  override val loadedAlters: StateFlow<Map<Int, APIState<MyAlter>>> = _loadedAlters

  private val _tags = MutableStateFlow<APIState<List<MyTag>>>(APIState.Loading())
  override val tags: StateFlow<APIState<List<MyTag>>> = _tags

  private val _globalJournals =
    MutableStateFlow<APIState<List<GlobalJournalEntry>>>(APIState.Loading())
  override val globalJournals: StateFlow<APIState<List<GlobalJournalEntry>>> = _globalJournals

  private val _alterJournals =
    MutableStateFlow<Map<Int, List<AlterJournalEntry>>>(hashMapOf())
  override val alterJournals: StateFlow<Map<Int, List<AlterJournalEntry>>> = _alterJournals

  private val _polls = MutableStateFlow<APIState<List<Poll>>>(APIState.Loading())
  override val polls: StateFlow<APIState<List<Poll>>> = _polls

  private val _fronts = MutableStateFlow<APIState<List<MyFrontItem>>>(APIState.Loading())
  override val fronts: StateFlow<APIState<List<MyFrontItem>>> = _fronts

  private val _frontHistory =
    MutableStateFlow<
        Map<MonthYearPair,
            APIState<List<Pair<Triple<Int, Month, Int>, MutableList<FrontHistoryItem>>>>
            >
        >(hashMapOf())

  override val frontHistory: StateFlow<
      Map<MonthYearPair,
          APIState<List<Pair<Triple<Int, Month, Int>, MutableList<FrontHistoryItem>>>>
          >
      > = _frontHistory

  private val _friends = MutableStateFlow<APIState<List<FriendshipContainer>>>(APIState.Loading())
  override val friends: StateFlow<APIState<List<FriendshipContainer>>> = _friends

  private val _friendDataMap =
    MutableStateFlow<Map<String, APIState<CollatedFriendData>>>(hashMapOf())
  override val friendDataMap: StateFlow<Map<String, APIState<CollatedFriendData>>> = _friendDataMap

  private val _friendRequests = MutableStateFlow<APIState<FriendRequests>>(APIState.Loading())
  override val friendRequests: StateFlow<APIState<FriendRequests>> = _friendRequests

  private val _encryptionIsInitializing: MutableStateFlow<Boolean> = MutableStateFlow(false)
  override val encryptionIsInitializing: StateFlow<Boolean> = _encryptionIsInitializing

  override fun loadClient(initialToken: String, settingsInterface: SettingsInterface) =
    coroutineScope.launch {
      clientLoadMutex.withLock {
        try {
      // Local guest mode: deliberately do not parse JWTs or create a Phoenix socket.
      token.value = ""
      if (!_initComplete.value) {
        val defaultSystem = MySystem(
          autoproxyMode = "off", id = "local-guest", lifetimeAlterCount = 0,
          showSystemTag = false, fields = emptyList(), encryptionInitialized = false
        )
        val savedSystem = withContext(Dispatchers.IO) {
          platformUtilities.readLocalDataStrict("octocon-local-system.json")
            ?.let { globalSerializer.decodeFromString<MySystem>(it) }
        }
        _systemMe.tryEmit(APIState.Success(savedSystem ?: defaultSystem))
        val savedAlters = withContext(Dispatchers.IO) {
          platformUtilities.readLocalDataStrict("octocon-local-alters.json")
            ?.let { globalSerializer.decodeFromString<List<MyAlter>>(it) }
            .orEmpty()
        }
        _alters.tryEmit(APIState.Success(savedAlters))
        _loadedAlters.tryEmit(emptyMap())
        val savedTags = readLocalList<MyTag>("octocon-local-tags.json")
        val savedJournals = readLocalList<GlobalJournalEntry>("octocon-local-journal.json")
        val savedFronts = withContext(Dispatchers.IO) {
          val rawFronts = platformUtilities.readLocalDataStrict("octocon-local-fronts.json")
          val frontModels = rawFronts?.let { raw ->
            runCatching { globalSerializer.decodeFromString<List<MyFront>>(raw) }
              .getOrElse { globalSerializer.decodeFromString<List<MyFrontItem>>(raw).map { it.front } }
          }.orEmpty()
          frontModels.map { front ->
            val alter = savedAlters.firstOrNull { it.id == front.alterID }
            val bare = alter?.let {
              BareAlter(id = it.id, avatarUrl = it.avatarUrl, color = it.color, name = it.name, pronouns = it.pronouns, pinned = it.pinned)
            } ?: BareAlter(id = front.alterID)
            MyFrontItem(
              alter = bare,
              front = front,
              primary = front.timeEnd == null && savedSystem?.primaryFront == front.alterID
            )
          }
        }
        val savedAlterJournals = withContext(Dispatchers.IO) {
          platformUtilities.readLocalDataStrict("octocon-local-alter-journals.json")
            ?.let { globalSerializer.decodeFromString<Map<Int, List<AlterJournalEntry>>>(it) }
            .orEmpty()
        }
        val persistedLastAlterId = withContext(Dispatchers.IO) {
          platformUtilities.readLocalDataStrict("octocon-local-last-alter-id.json")?.toIntOrNull()
        }
        // Older installations may not have the sequence file. Only then scan message history
        // to recover the maximum ID; current installs avoid loading the entire chat log at startup.
        val savedMessages = if (persistedLastAlterId == null) {
          withContext(Dispatchers.IO) {
            platformUtilities.readLocalDataStrict("chat_messages.json")
              ?.let { globalSerializer.decodeFromString<List<MessageEntity>>(it) }
              .orEmpty()
          }
        } else {
          emptyList()
        }
        val historicalMaxAlterId = maxOf(
          savedAlters.maxOfOrNull { it.id } ?: 0,
          savedFronts.maxOfOrNull { it.front.alterID } ?: 0,
          savedMessages.maxOfOrNull { it.senderAlterId } ?: 0,
          savedJournals.flatMap { it.alters }.maxOrNull() ?: 0
        )
        alterIdSequence = MonotonicAlterIdSequence(maxOf(persistedLastAlterId ?: 0, historicalMaxAlterId))
        withContext(Dispatchers.IO) {
          platformUtilities.writeLocalData("octocon-local-last-alter-id.json", alterIdSequence.lastIssued.toString())
        }
        _tags.tryEmit(APIState.Success(savedTags))
        _globalJournals.tryEmit(APIState.Success(savedJournals))
        _alterJournals.tryEmit(savedAlterJournals)
        _polls.tryEmit(APIState.Success(emptyList()))
        _fronts.tryEmit(APIState.Success(savedFronts))
        platformUtilities.updateFrontNotification(
          savedFronts.filter { it.front.timeEnd == null }.map { it.alter.name ?: "Альтер #${it.alter.id}" },
          frontChanged = false
        )
        _friends.tryEmit(APIState.Success(emptyList()))
        _initComplete.tryEmit(true)
      }
        } catch (error: CancellationException) {
          throw error
        } catch (error: Throwable) {
          platformLog("Local startup data was not loaded: ${error.message}")
          platformUtilities.showAlert(
            "Не удалось прочитать локальные данные. Исходные файлы не изменены; проверьте резервную копию."
          )
        }
      }
    }

  override fun logOut(soft: Boolean) {
    if (soft) invalidatePushNotificationToken()
    _initComplete.tryEmit(false)
    token.value = ""
    socketSession?.disconnect()
  }

  override suspend fun generateRecoveryCode(): Pair<String, String> {
    return platformUtilities.generateRecoveryCode()
  }

  override fun setupEncryption(recoveryCodeJWE: String, settingsInterface: SettingsInterface) {
    coroutineScope.launch(Dispatchers.Default) {
      // val publicKeyPEM = platformUtilities.getPublicKey()

      sendAPIRequest<KeyResponse>(
        Post,
        "settings/setup-encryption",
        buildRequestBody(
          mapOf(
            "recovery_code" to globalSerializer.encodeToJsonElement(recoveryCodeJWE)
            // "public_key" to globalSerializer.encodeToJsonElement(publicKeyPEM),
          )
        )
      ) { isSuccess, response ->
        coroutineScope.launch {
          withContext(Dispatchers.Default) {
            if (isSuccess) {
              _encryptionIsInitializing.tryEmit(true)
              val encryptedKey = response.data!!.key
              val decryptedKey = platformUtilities.decryptEncryptionKey(encryptedKey)

              platformUtilities.setupEncryptionKey(decryptedKey)?.let {
                settingsInterface.pushSettings(it)
              }
              _encryptionIsInitializing.tryEmit(false)
            }
          }
        }
      }
    }
  }

  override fun resetEncryption() =
    sendAPIRequest(
      Post,
      "settings/reset-encryption"
    )

  override fun recoverEncryption(
    recoveryCode: String,
    settingsInterface: SettingsInterface,
    onFailure: (error: String) -> Unit
  ) {
    coroutineScope.launch(Dispatchers.Default) {
      sendAPIRequest<KeyResponse>(
        Post,
        "settings/recover-encryption",
        buildRequestBody(
          mapOf(
            "recovery_code" to globalSerializer.encodeToJsonElement(
              platformUtilities.recoveryCodeToJWE(
                recoveryCode.chunked(4).joinToString("-")
              )
            )
          )
        )
      ) { isSuccess, response ->
        coroutineScope.launch {
          withContext(Dispatchers.Default) {
            if (isSuccess) {
              _encryptionIsInitializing.tryEmit(true)
              val encryptedKey = response.data!!.key
              val decryptedKey = platformUtilities.decryptEncryptionKey(encryptedKey)

              platformUtilities.setupEncryptionKey(decryptedKey)?.let {
                settingsInterface.pushSettings(it)
              }
              _encryptionIsInitializing.tryEmit(false)
            } else {
              onFailure(response.error!!)
            }
          }
        }
      }
    }
  }

  private fun handleChannelMessage(message: ChannelMessage, settingsInterface: SettingsInterface) {
    when (message) {
      is ChannelMessage.AlterDeleted -> {
        if (_alters.value !is APIState.Success) return
        _alters.tryEmit(APIState.Success(_alters.value.ensureData.filter { it.id != message.alterID }))
        if (_loadedAlters.value.containsKey(message.alterID)) {
          _loadedAlters.tryEmit(
            _loadedAlters.value.toMutableMap().apply {
              this.remove(message.alterID)
            }
          )
        }
        // We need to invalidate the front history so there isn't a stale reference
        if (_frontHistory.value.isEmpty()) {
          clearAllFrontHistory()
        }
      }

      is ChannelMessage.AlterCreated -> {
        if (_alters.value !is APIState.Success) return
        _alters.tryEmit(APIState.Success(_alters.value.ensureData.plus(message.alter)))
        _loadedAlters.tryEmit(
          _loadedAlters.value.toMutableMap().apply {
            this[message.alter.id] = APIState.Success(message.alter)
          }
        )
      }

      is ChannelMessage.AltersCreated -> {
        if (_alters.value !is APIState.Success) return
        _alters.tryEmit(APIState.Success(_alters.value.ensureData.plus(message.alters)))
      }

      is ChannelMessage.AlterUpdated -> {
        if (_alters.value !is APIState.Success) return
        _alters.tryEmit(APIState.Success(_alters.value.ensureData.map {
          if (it.id == message.alter.id) {
            message.alter
          } else {
            it
          }
        }))
        if (_loadedAlters.value.containsKey(message.alter.id)) {
          _loadedAlters.tryEmit(
            _loadedAlters.value.toMutableMap().apply {
              this[message.alter.id] = APIState.Success(message.alter)
            }
          )
        }
      }

      is ChannelMessage.FrontingEnded -> {
        if (_fronts.value !is APIState.Success) return
        _fronts.tryEmit(APIState.Success(_fronts.value.ensureData.filter { it.front.alterID != message.alterID }))
        clearAllFrontHistory()
      }

      is ChannelMessage.FrontingStarted -> {
        if (_fronts.value !is APIState.Success) return
        _fronts.tryEmit(
          APIState.Success(
            _fronts.value.ensureData.plus(
              message.frontItem
            )
          )
        )
      }

      is ChannelMessage.FrontUpdated -> {
        if (_fronts.value !is APIState.Success) return

        if (_fronts.value.ensureData.none { it.front.id == message.frontItem.front.id }) {
          _frontHistory.tryEmit(
            _frontHistory.value.mapValues { (_, value) ->
              return@mapValues if (value.isSuccess) {
                APIState.Success(value.ensureData.map { (triple, second) ->
                  Pair(triple, second.map {
                    if (it.frontID == message.frontItem.front.id) {
                      it.copy(comment = message.frontItem.front.comment)
                    } else it
                  })
                })
                value
              } else {
                value
              }
            }
          )
        } else {
          _fronts.tryEmit(APIState.Success(_fronts.value.ensureData.map {
            if (it.front.id == message.frontItem.front.id) message.frontItem else it
          }))
        }
      }

      is ChannelMessage.FrontDeleted -> {
        if (_fronts.value !is APIState.Success) return
        if (_frontHistory.value.isEmpty()) return

        _frontHistory.tryEmit(
          _frontHistory.value.mapValues { (_, value) ->
            return@mapValues if (value.isSuccess) {
              APIState.Success(value.ensureData.map { (triple, second) ->
                Pair(triple, second.filter { it.frontID != message.frontID }.toMutableList())
              })
            } else {
              value
            }
          }
        )
      }

      is ChannelMessage.FrontingSet -> {
        if (_fronts.value !is APIState.Success) return
        _fronts.tryEmit(APIState.Success(listOf(message.frontItem)))
      }

      is ChannelMessage.PrimaryFrontSet -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              primaryFront = message.alterID
            )
          )
        )
      }

      is ChannelMessage.TagCreated -> {
        if (_tags.value !is APIState.Success) return
        _tags.tryEmit(
          APIState.Success(
            _tags.value.ensureData.plus(message.tag).sortedLocaleAware { it.name }
          )
        )
      }

      is ChannelMessage.TagDeleted -> {
        if (_tags.value !is APIState.Success) return
        _tags.tryEmit(
          APIState.Success(
            _tags.value.ensureData.filter { it.id != message.tagID }.map {
              // Make all children root tags
              if (it.parentTagID == message.tagID) {
                it.copy(parentTagID = null)
              } else {
                it
              }
            }
          )
        )
      }

      is ChannelMessage.TagUpdated -> {
        if (_tags.value !is APIState.Success) return
        _tags.tryEmit(
          APIState.Success(
            _tags.value.ensureData.map {
              if (it.id == message.tag.id) {
                message.tag
              } else {
                it
              }
            }.sortedLocaleAware { it.name }
          )
        )
      }

      is ChannelMessage.FieldsUpdated -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              fields = message.fields
            )
          )
        )
      }

      is ChannelMessage.SelfUpdated -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            message.data
          )
        )
      }

      is ChannelMessage.UsernameUpdated -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              username = message.username
            )
          )
        )
      }

      is ChannelMessage.FriendAdded -> {
        if (_friends.value !is APIState.Success) return

        _friends.tryEmit(
          APIState.Success(
            _friends.value.ensureData.plus(
              FriendshipContainer(
                friend = message.friend,
                friendship = message.friendship,
                fronting = message.fronting
              )
            )
          )
        )
      }

      is ChannelMessage.FriendRemoved -> {
        if (_friends.value !is APIState.Success) return
        _friends.tryEmit(
          APIState.Success(
            _friends.value.ensureData.filter { it.friend.id != message.friendID }
          )
        )
      }

      is ChannelMessage.FriendRequestReceived -> {
        if (_friendRequests.value !is APIState.Success) return

        _friendRequests.tryEmit(
          APIState.Success(
            _friendRequests.value.ensureData.copyWithAppendIncoming(
              FriendRequest.Incoming(
                request = message.request,
                system = message.system
              )
            )
          )
        )
      }

      is ChannelMessage.FriendRequestRemoved -> {
        if (_friendRequests.value !is APIState.Success) return
        _friendRequests.tryEmit(
          APIState.Success(
            _friendRequests.value.ensureData.copy(
              incoming = _friendRequests.value.ensureData.incoming.filter {
                it.system.id != message.systemID
              },
              outgoing = _friendRequests.value.ensureData.outgoing.filter {
                it.system.id != message.systemID
              }
            )
          )
        )
      }

      is ChannelMessage.FriendRequestSent -> {
        if (_friendRequests.value !is APIState.Success) return

        _friendRequests.tryEmit(
          APIState.Success(
            _friendRequests.value.ensureData.copyWithAppendOutgoing(
              FriendRequest.Outgoing(
                request = message.request,
                system = message.system
              )
            )
          )
        )
      }

      is ChannelMessage.FriendTrusted -> {
        if (_friends.value !is APIState.Success) return
        _friends.tryEmit(
          APIState.Success(
            _friends.value.ensureData.map {
              if (it.friend.id == message.friendID) {
                it.copy(friendship = it.friendship.copy(level = FriendshipLevel.TrustedFriend))
              } else {
                it
              }
            }
          )
        )
      }

      is ChannelMessage.FriendUntrusted -> {
        if (_friends.value !is APIState.Success) return
        _friends.tryEmit(
          APIState.Success(
            _friends.value.ensureData.map {
              if (it.friend.id == message.friendID) {
                it.copy(friendship = it.friendship.copy(level = FriendshipLevel.Friend))
              } else {
                it
              }
            }
          )
        )
      }

      is ChannelMessage.GlobalJournalEntryCreated -> {
        if (_globalJournals.value !is APIState.Success) return
        _globalJournals.tryEmit(
          APIState.Success(
            _globalJournals.value.ensureData.plus(message.entry)
              .sortedByDescending { it.insertedAt }
          )
        )
      }

      is ChannelMessage.GlobalJournalEntryDeleted -> {
        if (_globalJournals.value !is APIState.Success) return
        _globalJournals.tryEmit(
          APIState.Success(
            _globalJournals.value.ensureData.filter { it.id != message.entryID }
          )
        )
      }

      is ChannelMessage.GlobalJournalEntryUpdated -> {
        if (_globalJournals.value !is APIState.Success) return
        _globalJournals.tryEmit(
          APIState.Success(
            _globalJournals.value.ensureData.map {
              if (it.id == message.entry.id) {
                message.entry
              } else {
                it
              }
            }.sortedByDescending { it.insertedAt }
          )
        )
      }

      is ChannelMessage.AlterJournalEntryCreated -> {
        val newMap = _alterJournals.value.toMutableMap()
        newMap[message.entry.alterID] =
          newMap[message.entry.alterID].orEmpty().plus(message.entry)

        _alterJournals.tryEmit(newMap)
      }

      is ChannelMessage.AlterJournalEntryDeleted -> {
        _alterJournals.tryEmit(
          _alterJournals.value.mapValues { (_, value) ->
            value.filter { it.id != message.entryID }
          }
        )
      }

      is ChannelMessage.AlterJournalEntryUpdated -> {
        val newMap = _alterJournals.value.toMutableMap()
        newMap[message.entry.alterID] = newMap[message.entry.alterID].orEmpty().map {
          if (it.id == message.entry.id) {
            message.entry
          } else {
            it
          }
        }

        _alterJournals.tryEmit(newMap)
      }

      is ChannelMessage.PollCreated -> {
        if (_polls.value !is APIState.Success) return
        _polls.tryEmit(
          APIState.Success(
            _polls.value.ensureData.plus(message.poll)
          )
        )
      }

      is ChannelMessage.PollUpdated -> {
        if (_polls.value !is APIState.Success) return
        _polls.tryEmit(
          APIState.Success(
            _polls.value.ensureData.map {
              if (it.id == message.poll.id) {
                message.poll
              } else {
                it
              }
            }
          )
        )
      }

      is ChannelMessage.PollDeleted -> {
        if (_polls.value !is APIState.Success) return
        _polls.tryEmit(
          APIState.Success(
            _polls.value.ensureData.filter { it.id != message.pollID }
          )
        )
      }

      is ChannelMessage.DiscordAccountLinked -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              discordID = message.discordID
            )
          )
        )
      }

      is ChannelMessage.GoogleAccountLinked -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              email = message.email
            )
          )
        )
      }

      is ChannelMessage.AppleAccountLinked -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              appleID = message.appleID
            )
          )
        )
      }

      is ChannelMessage.DiscordAccountUnlinked -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              discordID = null
            )
          )
        )
      }

      is ChannelMessage.GoogleAccountUnlinked -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              email = null
            )
          )
        )
      }

      is ChannelMessage.AppleAccountUnlinked -> {
        if (_systemMe.value !is APIState.Success) return
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              appleID = null
            )
          )
        )
      }

      is ChannelMessage.EncryptedDataWiped -> {
        _alterJournals.tryEmit(hashMapOf())
        _globalJournals.tryEmit(APIState.Success(emptyList()))
        if (_systemMe.value is APIState.Success) {
          _systemMe.tryEmit(
            APIState.Success(_systemMe.value.ensureData.copy(encryptionInitialized = false))
          )
        }
      }

      is ChannelMessage.AccountDeleted -> {
        logOut(soft = false)
        settingsInterface.nukeEverything(true)
      }

      is ChannelMessage.AltersWiped -> {
        _alters.tryEmit(APIState.Success(emptyList()))
        _loadedAlters.tryEmit(hashMapOf())
        _systemMe.tryEmit(
          APIState.Success(
            _systemMe.value.ensureData.copy(
              primaryFront = null,
              lifetimeAlterCount = 0
            )
          )
        )
        clearAllFrontHistory()
      }

      is ChannelMessage.BatchedInitAlters -> {
        val base = if(_alters.value is APIState.Loading) emptyList() else _alters.value.ensureData
        _alters.tryEmit(APIState.Success(base + message.alters))
        println("Received batched alters init #${message.batchIndex} of ${message.totalBatches} with ${message.alters.size} alters")
      }
      is ChannelMessage.BatchedInitTags -> {
        val base = if(_tags.value is APIState.Loading) emptyList() else _tags.value.ensureData
        val data = base.plus(message.tags).let {
          if(message.batchIndex == message.totalBatches) {
            it.sortedLocaleAware { tag -> tag.name }
          } else it
        }
        _tags.tryEmit(APIState.Success(data))

        println("Received batched tags init #${message.batchIndex} of ${message.totalBatches} with ${message.tags.size} tags")
      }
      is ChannelMessage.BatchedInitFronts -> {
        val base = if(_fronts.value is APIState.Loading) emptyList() else _fronts.value.ensureData
        _fronts.tryEmit(APIState.Success(base + message.fronts))
        println("Received batched fronts init #${message.batchIndex} of ${message.totalBatches} with ${message.fronts.size} fronts")
      }
      is ChannelMessage.BatchedInitComplete -> {
        _initComplete.value = true
      }

      is ChannelMessage.SPImportComplete -> {
        reloadAlters(true)
        reloadFronts(true)
        reloadTags(true)
      }

      is ChannelMessage.PKImportComplete -> {
        reloadAlters(true)
        reloadFronts(true)
        reloadTags(true)
      }

      is ChannelMessage.Error -> {
        // TODO: Snackbar?
        platformLog("Error: ${message.error}")
      }

      else -> {}
    }
  }

  /* --------------- BULK RESOURCES --------------- */
  override fun reloadAlters(pushLoadingState: Boolean) =
    loadResourceOverSocket(
      _alters,
      endpoint = "systems/me/alters",
      pushLoadingState = pushLoadingState
    )

  override fun reloadTags(pushLoadingState: Boolean) =
    loadResourceOverSocket(
      _tags,
      endpoint = "systems/me/tags",
      pushLoadingState = pushLoadingState,
      postProcessorFunction = { it.sortedLocaleAware { tag -> tag.name } }
    )

  override fun reloadFronts(pushLoadingState: Boolean) =
    if (socketSession == null) {
      // The local front list is the source of truth in guest mode; never replace it with an empty API result.
      coroutineScope.launch {
        if (_fronts.value !is APIState.Success) {
          _fronts.emit(APIState.Success(emptyList()))
        }
      }
    } else {
      loadResourceOverSocket(
        _fronts,
        endpoint = "systems/me/fronting",
        pushLoadingState = pushLoadingState
      )
    }

  override fun loadFrontHistory(
    monthYearPair: MonthYearPair,
    force: Boolean,
    pushLoadingState: Boolean,
    successCallback: (() -> Unit)?
  ) {
    val startAnchor =
      LocalDateTime(
        monthYearPair.first,
        monthYearPair.second,
        1,
        0,
        0,
        0
      )
        .toInstant(TimeZone.currentSystemDefault())
        .toEpochMilliseconds() / 1000
    val endAnchor =
      LocalDateTime(
        monthYearPair.first,
        monthYearPair.second,
        monthDays(monthYearPair.first, Month(monthYearPair.second)),
        23,
        59,
        59
      )
        .toInstant(TimeZone.currentSystemDefault())
        .toEpochMilliseconds() / 1000

    if (socketSession == null) {
      val localFronts = (_fronts.value as? APIState.Success)?.data.orEmpty()
        .map { it.front }
        .filter { it.timeStart.toEpochMilliseconds() <= endAnchor * 1000 && (it.timeEnd?.toEpochMilliseconds() ?: Long.MAX_VALUE) >= startAnchor * 1000 }
      val clustered = runCatching { clusterFrontData(localFronts, monthYearPair.second, monthYearPair.first) }
        .getOrElse { emptyList() }
      _frontHistory.tryEmit(_frontHistory.value.toMutableMap().apply {
        this[monthYearPair] = APIState.Success(clustered)
      })
      successCallback?.invoke()
      return
    }

    if (
      !force
      && _frontHistory.value[monthYearPair] != null
      && _frontHistory.value[monthYearPair] is APIState.Success
    ) return

    if (pushLoadingState) {
      _frontHistory.tryEmit(_frontHistory.value.toMutableMap().apply {
        this[monthYearPair] = APIState.Loading()
      })
    }

    sendAPIRequest<List<MyFront>>(
      Get,
      "systems/me/front/between?start=$startAnchor&end=$endAnchor"
    ) { isSuccess, response ->
      if (isSuccess) {
        successCallback?.invoke()
        _frontHistory.tryEmit(
          _frontHistory.value.toMutableMap().apply {
            this[monthYearPair] =
              APIState.Success(clusterFrontData(response.data!!, monthYearPair.second, monthYearPair.first))
          }
        )
      } else {
        _frontHistory.tryEmit(
          _frontHistory.value.toMutableMap().apply {
            this[monthYearPair] = APIState.Error("Failed to load front history")
          }
        )
      }
    }
  }

  private fun clearAllFrontHistory() = _frontHistory.tryEmit(hashMapOf())

  private fun clearMonthFrontHistory(monthYearPair: MonthYearPair) =
    _frontHistory.tryEmit(
      _frontHistory.value.toMutableMap().apply {
        this.remove(monthYearPair)
      }
    )

  override fun reloadFriends(pushLoadingState: Boolean) =
    loadResourceOverSocket(
      _friends,
      endpoint = "friends",
      pushLoadingState = pushLoadingState
    )

  override fun reloadFriendRequests(pushLoadingState: Boolean) =
    loadResourceOverSocket(
      _friendRequests,
      endpoint = "friend-requests",
      pushLoadingState = pushLoadingState
    )

  override fun reloadGlobalJournals(pushLoadingState: Boolean) =
    loadResourceOverSocket(
      _globalJournals,
      endpoint = "journals",
      pushLoadingState = pushLoadingState
    )

  override fun loadAlterJournals(alterID: Int) {
    // Alter journals are local-only in guest mode; the local store is loaded at startup.
    if (alterID !in _alterJournals.value) {
      _alterJournals.value = _alterJournals.value + (alterID to emptyList())
    }
  }

  override fun reloadPolls(pushLoadingState: Boolean) =
    loadResourceOverSocket(
      _polls,
      endpoint = "polls",
      pushLoadingState = pushLoadingState
    )

  private inline fun <reified ResponseType> loadResourceOverSocket(
    stateFlow: MutableStateFlow<APIState<ResponseType>>,
    endpoint: String,
    pushLoadingState: Boolean = true,
    noinline postProcessorFunction: ((ResponseType) -> ResponseType)? = null
  ) =
    coroutineScope.launch {
      // No socket exists in guest mode. Complete list resources locally instead
      // of publishing Loading and waiting for a response that can never arrive.
      if (socketSession == null) {
        @Suppress("UNCHECKED_CAST")
        val emptyValue: ResponseType = when (endpoint) {
          "systems/me/alters", "systems/me/tags", "systems/me/fronting",
          "friends", "journals", "polls" -> emptyList<Any>() as ResponseType
          "friend-requests" -> FriendRequests() as ResponseType
          else -> return@launch
        }
        stateFlow.emit(APIState.Success(postProcessorFunction?.invoke(emptyValue) ?: emptyValue))
        return@launch
      }
      if (pushLoadingState) {
        stateFlow.emit(APIState.Loading())
      }
      try {
        withContext(ioDispatcher) {
          socketSession!!.sendMessage(
            "endpoint",
            buildEndpointPayload(Get, endpoint)
          ) {
            val (_, response) = responseFromAdapterMessage<ResponseType>(it)
            val resState = response.toState()
            if (resState is APIState.Success) {
              stateFlow.emit(
                APIState.Success(
                  postProcessorFunction?.invoke(resState.data) ?: resState.data
                )
              )
            } else {
              stateFlow.emit(resState)
            }
          }
        }
      } catch (e: Exception) {
        e.printStackTrace()
        stateFlow.emit(
          APIState.Error("Network request failed. Are you connected to the internet?")
        )
      }
    }

  /*
   *
   * --------------- API ---------------
   *
   */

  /* --------------- ALTERS --------------- */

  override fun createAlter(name: String) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    val current = (_alters.value as? APIState.Success)?.data.orEmpty()
    val now = kotlin.time.Clock.System.now()
    val alter = MyAlter(
      fields = emptyList(),
      id = nextAlterId(),
      name = cleanName,
      securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE,
      insertedAt = now,
      updatedAt = now,
      userID = "local-guest"
    )
    _alters.tryEmit(APIState.Success(current + alter))
    _loadedAlters.value = _loadedAlters.value + (alter.id to APIState.Success(alter))
    persistLocalAlters()
  }

  override fun deleteAlter(alterID: Int) {
    val current = (_alters.value as? APIState.Success)?.data.orEmpty()
    _alters.tryEmit(APIState.Success(current.filterNot { it.id == alterID }))
    _loadedAlters.value = _loadedAlters.value - alterID
    val currentFronts = (_fronts.value as? APIState.Success)?.data.orEmpty()
    _fronts.tryEmit(APIState.Success(currentFronts.filterNot { it.front.alterID == alterID }))
    if ((_systemMe.value as? APIState.Success)?.data?.primaryFront == alterID) {
      (_systemMe.value as? APIState.Success)?.data?.let { system ->
        _systemMe.tryEmit(APIState.Success(system.copy(primaryFront = null)))
      }
    }
    persistLocalAlters()
    platformUtilities.updateWidgets()
  }

  override fun loadAlter(alterID: Int) {
    val alter = (_alters.value as? APIState.Success)?.data.orEmpty().find { it.id == alterID }
    _loadedAlters.value = _loadedAlters.value + (alterID to (alter?.let { APIState.Success(it) } ?: APIState.Error("Alter not found locally")))
  }

  override fun setAlterPinned(alterID: Int, pinned: Boolean) {
    val alter = (_alters.value as? APIState.Success)?.data.orEmpty().find { it.id == alterID } ?: return
    updateLocalAlter(alter.copy(pinned = pinned))
  }

  override suspend fun setLocalAvatarForDebug(alterID: Int, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
    val localPath = platformUtilities.storeLocalAvatar(alterID, bytes) ?: return@withContext false
    val alter = (_alters.value as? APIState.Success)?.data?.find { it.id == alterID } ?: return@withContext false
    val versionedPath = localPath.substringBefore('?') + "?v=" + kotlin.time.Clock.System.now().toEpochMilliseconds()
    updateLocalAlter(alter.copy(avatarUrl = versionedPath))
    true
  }

  override suspend fun restoreLocalAvatarUrls(urls: Map<Int, String?>) = withContext(Dispatchers.IO) {
    val current = (_alters.value as? APIState.Success)?.data.orEmpty()
    val updated = current.map { alter ->
      if (urls.containsKey(alter.id)) alter.copy(avatarUrl = urls[alter.id]) else alter
    }
    _alters.tryEmit(APIState.Success(updated))
    _loadedAlters.value = _loadedAlters.value + updated.associate { it.id to APIState.Success(it) }
    localWriteMutex.withLock {
      platformUtilities.writeLocalData("octocon-local-alters.json", globalSerializer.encodeToString(updated))
    }
  }

  override suspend fun debugGenerateAlters(count: Int): Int = withContext(Dispatchers.IO) {
    require(count in setOf(100, 1000, 3200)) { "Поддерживаются наборы 100, 1000 или 3200 альтеров." }
    localWriteMutex.withLock {
      val current = (_alters.value as? APIState.Success)?.data.orEmpty()
      val generatedIds = List(count) { nextAlterId() }
      val firstId = generatedIds.first()
      val now = kotlin.time.Clock.System.now()
      val generated = (0 until count).map { index ->
        app.octocon.app.api.model.MyAlter(
          fields = emptyList(),
          id = generatedIds[index],
          name = "Тестовый альтер " + (index + 1),
          alias = "debug-generated",
          color = DebugTestDataFactory.colors[index % DebugTestDataFactory.colors.size],
          securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE,
          insertedAt = now,
          updatedAt = now,
          userID = "local-guest"
        )
      }
      val updated = current + generated
      _alters.value = APIState.Success(updated)
      _loadedAlters.value = _loadedAlters.value + generated.associate { it.id to APIState.Success(it) }
      platformUtilities.writeLocalData("octocon-local-alters.json", globalSerializer.encodeToString(updated))
      val currentTags = (_tags.value as? APIState.Success)?.data.orEmpty()
      val groupCount = 8
      val debugTags = (0 until groupCount).map { group ->
        val members = generated.filterIndexed { index, _ -> index % groupCount == group }.map { it.id }
        app.octocon.app.api.model.MyTag(
          id = "debug-group-" + firstId + "-" + group,
          name = "Тестовая группа " + (group + 1),
          color = DebugTestDataFactory.colors[group % DebugTestDataFactory.colors.size],
          userId = "local-guest",
          alters = members,
          securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE,
          insertedAt = now,
          updatedAt = now
        )
      }
      val updatedTags = currentTags.filterNot { it.id.startsWith("debug-group-") } + debugTags
      _tags.value = APIState.Success(updatedTags)
      platformUtilities.writeLocalData("octocon-local-tags.json", globalSerializer.encodeToString(updatedTags))
      generated.size
    }
  }

  override suspend fun debugGenerateFrontHistory(days: Int): Int = withContext(Dispatchers.IO) {
    require(days == 7 || days == 30) { "Можно сгенерировать историю за 7 или 30 дней." }
    localWriteMutex.withLock {
      var alters = (_alters.value as? APIState.Success)?.data.orEmpty()
      if (alters.size < 3) {
        val missing = 3 - alters.size
        val generatedIds = List(missing) { nextAlterId() }
        val nowForAlters = kotlin.time.Clock.System.now()
        val generatedAlters = (0 until missing).map { index ->
          MyAlter(
            fields = emptyList(),
            id = generatedIds[index],
            name = "Тестовый альтер статистики ${index + 1}",
            alias = "debug-generated",
            color = DebugTestDataFactory.colors[index % DebugTestDataFactory.colors.size],
            securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE,
            insertedAt = nowForAlters,
            updatedAt = nowForAlters,
            userID = "local-guest"
          )
        }
        alters = alters + generatedAlters
        _alters.value = APIState.Success(alters)
        _loadedAlters.value = _loadedAlters.value + generatedAlters.associate { it.id to APIState.Success(it) }
        platformUtilities.writeLocalData("octocon-local-alters.json", globalSerializer.encodeToString(alters))
      }
      val selected = alters.takeLast(3)
      val now = kotlin.time.Clock.System.now()
      val nowMs = now.toEpochMilliseconds()
      val zone = TimeZone.currentSystemDefault()
      val today = now.toLocalDateTime(zone).date
      val startMs = today.minus(DatePeriod(days = days - 1)).atStartOfDayIn(zone).toEpochMilliseconds()
      // Debug fixtures must be visible even when the user previously reset statistics.
      platformUtilities.writeLocalData("octocon-local-stats-reset.json", startMs.toString())
      val intervals = DebugTestDataFactory.frontIntervals(selected.map { it.id }, days, startMs, nowMs)
        .mapIndexed { index, front -> front.copy(id = "debug-front-" + nowMs + "-" + index) }
      val wrappers = intervals.map { front ->
        val alter = selected.first { it.id == front.alterID }
        MyFrontItem(
          alter = BareAlter(
            id = alter.id, avatarUrl = alter.avatarUrl, color = alter.color,
            name = alter.name, pronouns = alter.pronouns, pinned = alter.pinned
          ),
          front = front,
          primary = false
        )
      }
      val existing = (_fronts.value as? APIState.Success)?.data.orEmpty()
        .filterNot { it.front.id.startsWith("debug-front-") }
      val combined = existing + wrappers
      _fronts.value = APIState.Success(combined)
      persistLocalFrontsLocked(combined)
      intervals.size
    }
  }

  override suspend fun debugGenerateMoodHistory(days: Int): Int = withContext(Dispatchers.IO) {
    require(days == 7 || days == 30) { "Можно сгенерировать историю за 7 или 30 дней." }
    localWriteMutex.withLock {
      val now = kotlin.time.Clock.System.now()
      val zone = TimeZone.currentSystemDefault()
      val today = now.toLocalDateTime(zone).date
      val start = today.minus(DatePeriod(days = days - 1))
      val startMs = start.atStartOfDayIn(zone).toEpochMilliseconds()
      platformUtilities.writeLocalData("octocon-local-stats-reset.json", startMs.toString())
      val generated = buildList {
        repeat(days) { index ->
          val date = start.plus(DatePeriod(days = index))
          val entryTime = Instant.fromEpochMilliseconds(
            date.atStartOfDayIn(zone).toEpochMilliseconds() + (10 + index % 9) * 60 * 60 * 1000L
          )
          add(GlobalJournalEntry(
            id = "debug-diary-$days-$index",
            title = "Тестовая запись дневника " + (index + 1),
            content = "Автоматически созданная запись за " + date + ".",
            locked = false,
            pinned = false,
            insertedAt = entryTime,
            updatedAt = entryTime,
            userId = "local-guest",
            alters = emptyList()
          ))
          add(GlobalJournalEntry(
            id = "debug-mood-$days-$index",
            title = "Тестовое состояние",
            content = "Тестовая отметка общего состояния за " + date + ".",
            locked = false,
            pinned = false,
            insertedAt = entryTime,
            updatedAt = entryTime,
            userId = "local-guest",
            alters = emptyList(),
            mood = (index * 3 + days) % 5,
            moodDate = date
          ))
        }
      }
      val existing = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
        .filterNot { it.id.startsWith("debug-mood-") || it.id.startsWith("debug-diary-") }
      val updated = existing + generated
      _globalJournals.value = APIState.Success(updated)
      platformUtilities.writeLocalData("octocon-local-journal.json", globalSerializer.encodeToString(updated))
      generated.size
    }
  }

  override suspend fun debugGenerateMealHistory(days: Int): Int = withContext(Dispatchers.IO) {
    require(days == 7 || days == 30) { "Можно сгенерировать историю за 7 или 30 дней." }
    localWriteMutex.withLock {
      val now = kotlin.time.Clock.System.now()
      val zone = TimeZone.currentSystemDefault()
      val today = now.toLocalDateTime(zone).date
      val start = today.minus(DatePeriod(days = days - 1))
      val startMs = start.atStartOfDayIn(zone).toEpochMilliseconds()
      platformUtilities.writeLocalData("octocon-local-stats-reset.json", startMs.toString())
      val mealNames = listOf("Завтрак", "Обед", "Ужин", "Перекус")
      val generated = buildList {
        repeat(days) { dayIndex ->
          val date = start.plus(DatePeriod(days = dayIndex))
          val count = if (dayIndex % 5 == 3) 1 else 2
          repeat(count) { mealIndex ->
            val mealNumber = (dayIndex * 2 + mealIndex) % mealNames.size
            val entryTime = Instant.fromEpochMilliseconds(
              date.atStartOfDayIn(zone).toEpochMilliseconds() + (8 + mealIndex * 5) * 60 * 60 * 1000L
            )
            add(GlobalJournalEntry(
              id = "debug-meal-$days-$dayIndex-$mealIndex",
              title = "Тестовая запись: " + mealNames[mealNumber],
              content = "Автоматически созданная запись для проверки статистики питания.",
              locked = false,
              pinned = false,
              insertedAt = entryTime,
              updatedAt = entryTime,
              userId = "local-guest",
              alters = emptyList(),
              mealDate = date
            ))
          }
        }
      }
      val existing = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
        .filterNot { it.id.startsWith("debug-meal-") }
      val updated = existing + generated
      _globalJournals.value = APIState.Success(updated)
      platformUtilities.writeLocalData("octocon-local-journal.json", globalSerializer.encodeToString(updated))
      generated.size
    }
  }

  override suspend fun debugClearStatisticsHistory(): Int = withContext(Dispatchers.IO) {
    localWriteMutex.withLock {
      val fronts = (_fronts.value as? APIState.Success)?.data.orEmpty()
      val remainingFronts = fronts.filterNot { it.front.id.startsWith("debug-front-") }
      val journals = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
      val remainingJournals = journals.filterNot {
        it.id.startsWith("debug-mood-") || it.id.startsWith("debug-meal-") || it.id.startsWith("debug-diary-")
      }
      val removed = (fronts.size - remainingFronts.size) + (journals.size - remainingJournals.size)
      _fronts.value = APIState.Success(remainingFronts)
      _globalJournals.value = APIState.Success(remainingJournals)
      persistLocalFrontsLocked(remainingFronts)
      platformUtilities.writeLocalData(
        "octocon-local-journal.json",
        globalSerializer.encodeToString(remainingJournals)
      )
      removed
    }
  }

  override suspend fun debugReloadLocalData(): String = withContext(Dispatchers.IO) {
    localWriteMutex.withLock {
      val alters = platformUtilities.readLocalData("octocon-local-alters.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<MyAlter>>(it) }.getOrNull() }
        ?: emptyList()
      val tags = platformUtilities.readLocalData("octocon-local-tags.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<MyTag>>(it) }.getOrNull() }
        ?: emptyList()
      val rawFronts = platformUtilities.readLocalData("octocon-local-fronts.json")
      val fronts = rawFronts?.let { raw ->
        runCatching { globalSerializer.decodeFromString<List<MyFront>>(raw) }.getOrNull()
      }.orEmpty().map { front ->
        val alter = alters.firstOrNull { it.id == front.alterID }
        MyFrontItem(
          alter = alter?.let { BareAlter(it.id, it.avatarUrl, it.color, it.name, it.pronouns, it.pinned) }
            ?: BareAlter(front.alterID),
          front = front,
          primary = front.timeEnd == null
        )
      }
      val system = platformUtilities.readLocalData("octocon-local-system.json")
        ?.let { runCatching { globalSerializer.decodeFromString<MySystem>(it) }.getOrNull() }
      val journals = platformUtilities.readLocalData("octocon-local-journal.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<GlobalJournalEntry>>(it) }.getOrNull() }
        ?: emptyList()
      val alterJournals = platformUtilities.readLocalData("octocon-local-alter-journals.json")
        ?.let { runCatching { globalSerializer.decodeFromString<Map<Int, List<AlterJournalEntry>>>(it) }.getOrNull() }
        ?: emptyMap()
      system?.let { _systemMe.value = APIState.Success(it) }
      _globalJournals.value = APIState.Success(journals)
      _alterJournals.value = alterJournals
      _alters.value = APIState.Success(alters)
      _loadedAlters.value = emptyMap()
      _tags.value = APIState.Success(tags)
      _fronts.value = APIState.Success(fronts)
      "Перечитано с диска: " + alters.size + " альтеров, " + tags.size +
        " тегов, " + fronts.size + " интервалов фронта, " + journals.size + " записей дневника."
    }
  }

  override suspend fun debugClearGeneratedData(): Int = withContext(Dispatchers.IO) {
    localWriteMutex.withLock {
      val alters = (_alters.value as? APIState.Success)?.data.orEmpty()
      val removedIds = alters.filter { it.alias == "debug-generated" }.map { it.id }.toSet()
      val remainingAlters = alters.filterNot { it.id in removedIds }
      val fronts = (_fronts.value as? APIState.Success)?.data.orEmpty()
        .filterNot { it.front.id.startsWith("debug-front-") || it.front.alterID in removedIds }
      val tags = (_tags.value as? APIState.Success)?.data.orEmpty()
        .filterNot { it.id.startsWith("debug-group-") }
      val journals = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
        .filterNot { it.id.startsWith("debug-mood-") || it.id.startsWith("debug-meal-") || it.id.startsWith("debug-diary-") }
      _globalJournals.value = APIState.Success(journals)
      platformUtilities.writeLocalData("octocon-local-journal.json", globalSerializer.encodeToString(journals))
      _alters.value = APIState.Success(remainingAlters)
      _loadedAlters.value = _loadedAlters.value.filterKeys { it !in removedIds }
      _fronts.value = APIState.Success(fronts)
      _tags.value = APIState.Success(tags)
      platformUtilities.writeLocalData("octocon-local-alters.json", globalSerializer.encodeToString(remainingAlters))
      platformUtilities.writeLocalData("octocon-local-fronts.json", globalSerializer.encodeToString(fronts.map { it.front }))
      platformUtilities.writeLocalData("octocon-local-tags.json", globalSerializer.encodeToString(tags))
      removedIds.size
    }
  }


  private suspend fun persistAlterAvatar(alterID: Int, requestId: Long, bytes: ByteArray): Boolean =
    runCatching {
      avatarWriteMutex.withLock {
        if (alterAvatarRequestIds.value[alterID] != requestId) return@withLock false
        val localPath = platformUtilities.storeLocalAvatar(alterID, bytes) ?: return@withLock false
        if (alterAvatarRequestIds.value[alterID] != requestId) return@withLock false
        val cacheVersion = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val versionedPath = localPath.substringBefore('?') + "?v=$cacheVersion-$requestId"
        val alter = (_alters.value as? APIState.Success)?.data?.find { it.id == alterID }
          ?: return@withLock false
        updateLocalAlter(alter.copy(avatarUrl = versionedPath))
        true
      }
    }.getOrDefault(false)

  override fun setAlterAvatar(
    alterID: Int,
    bytes: ByteArray,
    fileName: String,
    onComplete: (Boolean) -> Unit
  ): Any {
    val requestId = (alterAvatarRequestIds.value[alterID] ?: 0L) + 1L
    alterAvatarRequestIds.value = alterAvatarRequestIds.value + (alterID to requestId)
    return coroutineScope.launch(Dispatchers.IO) {
      val saved = persistAlterAvatar(alterID, requestId, bytes)
      withContext(Dispatchers.Main) {
        if (alterAvatarRequestIds.value[alterID] == requestId) onComplete(saved)
      }
    }
  }

  override fun setAlterAvatarFromImage(
    alterID: Int,
    prepareBytes: suspend () -> ByteArray,
    fileName: String,
    onComplete: (Boolean) -> Unit
  ) {
    val requestId = (alterAvatarRequestIds.value[alterID] ?: 0L) + 1L
    alterAvatarRequestIds.value = alterAvatarRequestIds.value + (alterID to requestId)
    coroutineScope.launch(Dispatchers.IO) {
      val saved = runCatching { prepareBytes() }.getOrNull()?.let { persistAlterAvatar(alterID, requestId, it) } ?: false
      withContext(Dispatchers.Main) {
        if (alterAvatarRequestIds.value[alterID] == requestId) onComplete(saved)
      }
    }
  }

  override fun removeAlterAvatar(alterID: Int) {
    alterAvatarRequestIds.value = alterAvatarRequestIds.value + (alterID to ((alterAvatarRequestIds.value[alterID] ?: 0L) + 1L))
    coroutineScope.launch(Dispatchers.IO) {
      avatarWriteMutex.withLock {
        val alter = (_alters.value as? APIState.Success)?.data?.find { it.id == alterID } ?: return@withLock
        updateLocalAlter(alter.copy(avatarUrl = null))
        alter.avatarUrl?.substringBefore('?')?.let(platformUtilities::deleteLocalAvatar)
      }
    }
  }

  /* --------------- FRONTS --------------- */

  override fun endFront(alterID: Int) {
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        val now = kotlin.time.Clock.System.now()
        val current = (_fronts.value as? APIState.Success)?.data.orEmpty()
        val hadActiveInterval = current.any { it.front.alterID == alterID && it.front.timeEnd == null }
        val updated = current.map { item ->
          if (item.front.alterID == alterID && item.front.timeEnd == null) item.copy(front = item.front.copy(timeEnd = now)) else item
        }
        _fronts.value = APIState.Success(updated)
        val system = (_systemMe.value as? APIState.Success)?.data
        if (system?.primaryFront == alterID) _systemMe.value = APIState.Success(system.copy(primaryFront = null))
        persistLocalFrontsLocked(updated)
        platformUtilities.updateFrontNotification(
          updated.filter { it.front.timeEnd == null }.map { it.alter.name ?: "Альтер #${it.alter.id}" },
          frontChanged = hadActiveInterval
        )
      }
      clearAllFrontHistory()
      platformUtilities.updateWidgets()
    }
  }

  // Adding a co-fronter preserves every other active alter; setting a front replaces the current set.
  override fun startFront(alterID: Int) = addLocalFront(alterID, closeExisting = false)

  override fun setFront(alterID: Int) = addLocalFront(alterID, closeExisting = true)

  override fun setPrimaryFront(alterID: Int?) {
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        val current = (_fronts.value as? APIState.Success)?.data.orEmpty()
        val activeAlterIds = current.asSequence()
          .filter { it.front.timeEnd == null }
          .map { it.front.alterID }
          .toSet()
        val selectedPrimary = alterID?.takeIf { it in activeAlterIds }
        (_systemMe.value as? APIState.Success)?.data?.let {
          _systemMe.value = APIState.Success(it.copy(primaryFront = selectedPrimary))
        }
        // Closed history records are never marked as current primary.
        val updated = current.map { item ->
          item.copy(primary = item.front.timeEnd == null && item.front.alterID == selectedPrimary)
        }
        _fronts.value = APIState.Success(updated)
        persistLocalFrontsLocked(updated)
      }
      platformUtilities.updateWidgets()
    }
  }

  override fun editFrontComment(frontID: String, comment: String) {
    val updatedComment = comment.take(20).ifBlank { null }
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        val current = (_fronts.value as? APIState.Success)?.data.orEmpty()
        val updated = current.map { item ->
          if (item.front.id == frontID) {
            item.copy(front = item.front.copy(comment = updatedComment))
          } else item
        }
        _fronts.value = APIState.Success(updated)
        persistLocalFrontsLocked(updated)

        // Update the visible history in place instead of clearing it and triggering
        // a full-screen loading state while the edited comment is saved.
        _frontHistory.value = _frontHistory.value.mapValues { (_, state) ->
          if (state is APIState.Success) {
            APIState.Success(
              state.data.map { (day, items) ->
                day to items.map { item ->
                  if (item.frontID == frontID) item.copy(comment = updatedComment) else item
                }.toMutableList()
              }
            )
          } else state
        }
      }
    }
  }

  override fun deleteFront(frontID: String) {
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        val current = (_fronts.value as? APIState.Success)?.data.orEmpty()
        val updated = current.filterNot { it.front.id == frontID }
        _fronts.value = APIState.Success(updated)
        persistLocalFrontsLocked(updated)

        // Rebuild every already-loaded month from the updated local front list.
        // Keep the existing cache keys and publish the replacement map only once.
        val updatedFronts = updated.map { it.front }
        _frontHistory.value = _frontHistory.value.mapValues { (monthYearPair, cachedState) ->
          if (cachedState is APIState.Success) {
            APIState.Success(
              clusterFrontData(
                updatedFronts,
                includeMonth = monthYearPair.second,
                includeYear = monthYearPair.first
              )
            )
          } else {
            cachedState
          }
        }
      }
    }
  }

  /* --------------- FRIENDS --------------- */

  override fun loadFriend(friendID: String) =
    sendAPIRequest<CollatedFriendDataRaw>(
      Get,
      "systems/${parseAmbiguousID(friendID)}/batch"
    ) { isSuccess, response ->
      _friendDataMap.tryEmit(
        _friendDataMap.value.toMutableMap().apply {
          this[friendID] = if (isSuccess) {
            APIState.Success(response.data!!.let { data ->
              val tags = data.tags.sortedLocaleAware { it.name }
              CollatedFriendData(
                friendship = data.friendship,
                tags = tags,
                tagMap = tags.mapIndexed { index, externalTag -> externalTag.id to index }.toMap(),
                alters = data.alters,
              )
            })
          } else {
            APIState.Error("Failed to load friend")
          }
        }
      )
    }

  override fun sendFriendRequest(friendID: String) =
    sendAPIRequest(
      Put,
      "friend-requests/${parseAmbiguousID(friendID)}"
    )

  override fun cancelFriendRequest(friendID: String) =
    sendAPIRequest(
      Delete,
      "friend-requests/${parseAmbiguousID(friendID)}"
    )

  override fun acceptFriendRequest(friendID: String) =
    sendAPIRequest(
      Post,
      "friend-requests/${parseAmbiguousID(friendID)}/accept"
    )

  override fun rejectFriendRequest(friendID: String) =
    sendAPIRequest(
      Post,
      "friend-requests/${parseAmbiguousID(friendID)}/reject"
    )

  override fun removeFriend(friendID: String) =
    sendAPIRequest(
      Delete,
      "friends/${parseAmbiguousID(friendID)}"
    )

  override fun trustFriend(friendID: String) =
    sendAPIRequest(
      Post,
      "friends/${parseAmbiguousID(friendID)}/trust"
    )

  override fun untrustFriend(friendID: String) =
    sendAPIRequest(
      Post,
      "friends/${parseAmbiguousID(friendID)}/untrust"
    )

  /* --------------- JOURNALS --------------- */

  override fun createGlobalJournalEntry(title: String) {
    val now = kotlin.time.Clock.System.now()
    val entry = GlobalJournalEntry(
      id = "local-${now.toEpochMilliseconds()}", title = title, content = null,
      color = null, locked = false, pinned = false, insertedAt = now,
      updatedAt = now, userId = "local-guest", alters = emptyList()
    )
    val current = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
    _globalJournals.tryEmit(APIState.Success(current + entry))
    persistLocalJournals()
  }

  private suspend inline fun <reified T> readLocalList(fileName: String): List<T> =
    withContext(Dispatchers.IO) {
      platformUtilities.readLocalDataStrict(fileName)
        ?.let { globalSerializer.decodeFromString<List<T>>(it) }
        .orEmpty()
    }

  private fun persistLocalTags() = persistLocalList("octocon-local-tags.json", (_tags.value as? APIState.Success)?.data.orEmpty())
  // Snapshot is read only after acquiring the mutex; callers that already hold it use the Locked variant.
  private fun persistLocalFronts() {
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        persistLocalFrontsLocked((_fronts.value as? APIState.Success)?.data.orEmpty())
      }
    }
  }

  private suspend fun persistLocalFrontsLocked(fronts: List<MyFrontItem>) {
    // Store the append-only interval list, not the UI wrapper containing alter/primary metadata.
    runCatching {
      platformUtilities.writeLocalData(
        "octocon-local-fronts.json",
        globalSerializer.encodeToString(fronts.map { it.front })
      )
    }.onFailure { platformLog("Failed to save octocon-local-fronts.json: ${it.message}") }
  }
  private fun persistLocalJournals() = persistLocalList("octocon-local-journal.json", (_globalJournals.value as? APIState.Success)?.data.orEmpty())

  private inline fun <reified T> persistLocalList(fileName: String, value: T) {
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        runCatching { platformUtilities.writeLocalData(fileName, globalSerializer.encodeToString(value)) }
          .onFailure { platformLog("Failed to save $fileName: ${it.message}") }
      }
    }
  }

  private fun persistLocalAlterJournals() {
    val snapshot = _alterJournals.value
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        runCatching {
          platformUtilities.writeLocalData("octocon-local-alter-journals.json", globalSerializer.encodeToString(snapshot))
        }.onFailure { platformLog("Failed to save local alter journals: ${it.message}") }
      }
    }
  }

  private fun createLocalTag(name: String, parentTagID: String?) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    val now = kotlin.time.Clock.System.now()
    val current = (_tags.value as? APIState.Success)?.data.orEmpty()
    val tag = MyTag(
      id = "local-${now.toEpochMilliseconds()}-${current.size}", name = cleanName,
      userId = "local-guest", alters = emptyList(),
      securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE,
      parentTagID = parentTagID, insertedAt = now, updatedAt = now
    )
    _tags.tryEmit(APIState.Success(current + tag))
    persistLocalTags()
  }

  private fun addLocalFront(alterID: Int, closeExisting: Boolean) {
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        val alter = (_alters.value as? APIState.Success)?.data.orEmpty().find { it.id == alterID }
          ?: return@withLock
        val now = kotlin.time.Clock.System.now()
        val current = (_fronts.value as? APIState.Success)?.data.orEmpty()
        if (!closeExisting && current.any { it.front.alterID == alterID && it.front.timeEnd == null }) return@withLock

        // Close all active intervals before appending the new interval; never alter closed records.
        val closed = if (closeExisting) current.map { item ->
          if (item.front.timeEnd == null) item.copy(front = item.front.copy(timeEnd = now)) else item
        } else current
        val currentPrimary = (_systemMe.value as? APIState.Success)?.data?.primaryFront
        val newIsPrimary = closeExisting
        val front = MyFront(
          id = "local-front-${now.toEpochMilliseconds()}-${localFrontSequence++}-${alterID}",
          alterID = alterID, timeStart = now, timeEnd = null, userID = "local-guest"
        )
        val bare = BareAlter(
          id = alter.id, avatarUrl = alter.avatarUrl, color = alter.color,
          name = alter.name, pronouns = alter.pronouns, pinned = alter.pinned
        )
        val updated = closed.map { item ->
          item.copy(primary = item.front.timeEnd == null && item.front.alterID == currentPrimary && !closeExisting)
        } + MyFrontItem(alter = bare, front = front, primary = newIsPrimary)
        _fronts.value = APIState.Success(updated)
        if (closeExisting) {
          (_systemMe.value as? APIState.Success)?.data?.let {
            _systemMe.value = APIState.Success(it.copy(primaryFront = alterID))
          }
        }
        persistLocalFrontsLocked(updated)
        platformUtilities.updateFrontNotification(
          updated.filter { it.front.timeEnd == null }.map { it.alter.name ?: "Альтер #${it.alter.id}" },
          frontChanged = true
        )
      }
      clearAllFrontHistory()
      platformUtilities.updateWidgets()
    }
  }

  private fun updateGlobalJournalEntry(entryID: String, transform: (GlobalJournalEntry) -> GlobalJournalEntry) {
    val current = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
    _globalJournals.tryEmit(APIState.Success(current.map { if (it.id == entryID) transform(it) else it }))
    persistLocalJournals()
  }

  private fun updateAlterJournalEntry(entryID: String, transform: (AlterJournalEntry) -> AlterJournalEntry) {
    _alterJournals.value = _alterJournals.value.mapValues { (_, entries) -> entries.map { if (it.id == entryID) transform(it) else it } }
    persistLocalAlterJournals()
  }

  fun updateLocalAlter(alter: MyAlter) {
    val current = (_alters.value as? APIState.Success)?.data.orEmpty()
    val updated = if (current.any { it.id == alter.id }) {
      current.map { if (it.id == alter.id) alter else it }
    } else {
      current + alter
    }
    _alters.tryEmit(APIState.Success(updated))
    _loadedAlters.value = _loadedAlters.value + (alter.id to APIState.Success(alter))
    val currentFronts = (_fronts.value as? APIState.Success)?.data
    if (currentFronts != null) {
      _fronts.tryEmit(APIState.Success(currentFronts.map { item ->
        if (item.alter.id == alter.id) {
          item.copy(alter = item.alter.copy(
            avatarUrl = alter.avatarUrl,
            color = alter.color,
            name = alter.name,
            pronouns = alter.pronouns,
            pinned = alter.pinned
          ))
        } else item
      }))
    }
    persistLocalAlters()
  }

  private fun persistLocalAlters() {
    // Coalesce bursts of edits (e.g. rapid field changes) into one background JSON write.
    localAltersPersistJob?.cancel()
    localAltersPersistJob = coroutineScope.launch(Dispatchers.IO) {
      delay(250)
      localWriteMutex.withLock {
        val snapshot = (_alters.value as? APIState.Success)?.data ?: return@withLock
        runCatching {
          platformUtilities.writeLocalData(
            "octocon-local-alters.json",
            globalSerializer.encodeToString(snapshot)
          )
        }.onFailure { platformLog("Failed to save local alters: ${it.message}") }
      }
    }
  }

  fun updateLocalTag(tag: MyTag) {
    val current = (_tags.value as? APIState.Success)?.data.orEmpty()
    val updated = if (current.any { it.id == tag.id }) {
      current.map { if (it.id == tag.id) tag else it }
    } else {
      current + tag
    }
    _tags.tryEmit(APIState.Success(updated))
    persistLocalTags()
  }

  override fun updateLocalAlterJournalEntry(alterID: Int, entry: AlterJournalEntry) {
    val current = _alterJournals.value[alterID].orEmpty()
    val updated = if (current.any { it.id == entry.id }) current.map { if (it.id == entry.id) entry else it } else current + entry
    _alterJournals.value = _alterJournals.value + (alterID to updated)
    persistLocalAlterJournals()
  }

  override fun updateLocalGlobalJournalEntry(entry: GlobalJournalEntry) {
    val current = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
    val updated = if (current.any { it.id == entry.id }) current.map { if (it.id == entry.id) entry else it } else current + entry
    _globalJournals.tryEmit(APIState.Success(updated))
    persistLocalJournals()
  }

  override fun deleteGlobalJournalEntry(entryID: String) {
    platformUtilities.cancelJournalReminder(entryID)
    _globalJournals.tryEmit(APIState.Success((_globalJournals.value as? APIState.Success)?.data.orEmpty().filterNot { it.id == entryID }))
    persistLocalJournals()
  }

  override suspend fun flushLocalGlobalJournals() {
    withContext(Dispatchers.IO) {
      localWriteMutex.withLock {
        val entries = (_globalJournals.value as? APIState.Success)?.data.orEmpty()
        platformUtilities.writeLocalData(
          "octocon-local-journal.json",
          globalSerializer.encodeToString(entries)
        )
      }
    }
  }

  override fun refreshLocalGlobalJournals() {
    coroutineScope.launch {
      val entries = readLocalList<GlobalJournalEntry>("octocon-local-journal.json")
      _globalJournals.tryEmit(APIState.Success(entries))
    }
  }

  override fun lockGlobalJournalEntry(entryID: String) = updateGlobalJournalEntry(entryID) { it.copy(locked = true) }

  override fun unlockGlobalJournalEntry(entryID: String) = updateGlobalJournalEntry(entryID) { it.copy(locked = false) }

  override fun pinGlobalJournalEntry(entryID: String) = updateGlobalJournalEntry(entryID) { it.copy(pinned = true) }

  override fun unpinGlobalJournalEntry(entryID: String) = updateGlobalJournalEntry(entryID) { it.copy(pinned = false) }

  override fun attachAlterToGlobalJournalEntry(entryID: String, alterID: Int) = updateGlobalJournalEntry(entryID) { it.copy(alters = (it.alters + alterID).distinct()) }

  override fun detachAlterFromGlobalJournalEntry(entryID: String, alterID: Int) = updateGlobalJournalEntry(entryID) { it.copy(alters = it.alters.filterNot { id -> id == alterID }) }

  override fun createAlterJournalEntry(alterID: Int, title: String) {
    val now = kotlin.time.Clock.System.now()
    val entry = AlterJournalEntry(
      id = "local-${now.toEpochMilliseconds()}", title = title, content = null, color = null,
      locked = false, pinned = false, insertedAt = now, updatedAt = now,
      userId = "local-guest", alterID = alterID
    )
    val updated = _alterJournals.value + (alterID to (_alterJournals.value[alterID].orEmpty() + entry))
    _alterJournals.value = updated
    persistLocalAlterJournals()
  }

  override fun deleteAlterJournalEntry(entryID: String) {
    _alterJournals.value = _alterJournals.value.mapValues { (_, entries) -> entries.filterNot { it.id == entryID } }
    persistLocalAlterJournals()
  }

  override fun lockAlterJournalEntry(entryID: String) = updateAlterJournalEntry(entryID) { it.copy(locked = true) }

  override fun unlockAlterJournalEntry(entryID: String) = updateAlterJournalEntry(entryID) { it.copy(locked = false) }

  override fun pinAlterJournalEntry(entryID: String) = updateAlterJournalEntry(entryID) { it.copy(pinned = true) }

  override fun unpinAlterJournalEntry(entryID: String) = updateAlterJournalEntry(entryID) { it.copy(pinned = false) }

  /* --------------- TAGS --------------- */

  override fun createTag(name: String) = createLocalTag(name, null)

  override fun createTag(name: String, parentTagID: String) = createLocalTag(name, parentTagID)

  override fun deleteTag(tagID: String) {
    val updated = (_tags.value as? APIState.Success)?.data.orEmpty().filterNot { it.id == tagID }.map { if (it.parentTagID == tagID) it.copy(parentTagID = null) else it }
    _tags.tryEmit(APIState.Success(updated))
    persistLocalTags()
  }

  override fun attachAlterToTag(tagID: String, alterID: Int) {
    val tag = (_tags.value as? APIState.Success)?.data.orEmpty().find { it.id == tagID } ?: return
    updateLocalTag(tag.copy(alters = (tag.alters + alterID).distinct()))
  }

  override fun detachAlterFromTag(tagID: String, alterID: Int) {
    val tag = (_tags.value as? APIState.Success)?.data.orEmpty().find { it.id == tagID } ?: return
    updateLocalTag(tag.copy(alters = tag.alters.filterNot { it == alterID }))
  }

  override fun setParentTagID(tagID: String, parentTagID: String) {
    val tag = (_tags.value as? APIState.Success)?.data.orEmpty().find { it.id == tagID } ?: return
    updateLocalTag(tag.copy(parentTagID = parentTagID))
  }

  override fun removeParentTagID(tagID: String) {
    val tag = (_tags.value as? APIState.Success)?.data.orEmpty().find { it.id == tagID } ?: return
    updateLocalTag(tag.copy(parentTagID = null))
  }

  /* --------------- POLLS --------------- */

  override fun createPoll(title: String, type: PollType, timeEnd: Instant?) =
    sendAPIRequest(
      Post,
      "polls",
      buildRequestBody(
        mutableMapOf(
          "title" to globalSerializer.encodeToJsonElement(title),
          "type" to globalSerializer.encodeToJsonElement(type),
        ).apply {
          if (timeEnd != null) {
            this["time_end"] = globalSerializer.encodeToJsonElement(timeEnd)
          }
        }
      )
    )

  override fun deletePoll(pollID: String) =
    sendAPIRequest(
      Delete,
      "polls/$pollID"
    )

  /* --------------- SETTINGS --------------- */
  override fun provideFirebaseMessagingToken(token: String) {
    firebaseMessagingToken = token
  }

  override fun updatePushNotificationToken() {
    launchIO {
      app.octocon.app.api.updatePushNotificationToken(token.value, firebaseMessagingToken)?.emitError()
    }
  }

  override fun invalidatePushNotificationToken() {
    launchIO {
      app.octocon.app.api.invalidatePushNotificationToken(
        token.value,
        firebaseMessagingToken
      )//?.emitError()
    }
  }

  private fun updateLocalSystem(transform: (MySystem) -> MySystem) {
    val current = (_systemMe.value as? APIState.Success)?.data ?: return
    val updated = transform(current)
    _systemMe.tryEmit(APIState.Success(updated))
    coroutineScope.launch(Dispatchers.IO) {
      localWriteMutex.withLock {
        runCatching {
          platformUtilities.writeLocalData("octocon-local-system.json", globalSerializer.encodeToString(updated))
        }.onFailure { platformLog("Failed to save local system profile: ${it.message}") }
      }
    }
  }

  override fun createCustomField(name: String, type: CustomFieldType) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
    updateLocalSystem { system -> system.copy(fields = system.fields + CustomField(
      id = "local-field-$now", name = cleanName, type = type,
      securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE
    )) }
  }

  override fun deleteCustomField(id: String) {
    updateLocalSystem { system -> system.copy(fields = system.fields.filterNot { it.id == id }) }
  }

  override fun editCustomField(id: String, field: CustomField) {
    updateLocalSystem { system -> system.copy(fields = system.fields.map { if (it.id == id) field else it }) }
  }

  override fun relocateCustomField(id: String, index: Int) {
    updateLocalSystem { system ->
      val fields = system.fields.toMutableList()
      val oldIndex = fields.indexOfFirst { it.id == id }
      if (oldIndex < 0) return@updateLocalSystem system
      val item = fields.removeAt(oldIndex)
      fields.add(index.coerceIn(0, fields.size), item)
      system.copy(fields = fields)
    }
  }

  override fun tryLinkDiscord(openUri: (String) -> Unit) {
    if (_systemMe.value !is APIState.Success) return
    sendAPIRequest<LinkTokenResponse>(
      Get,
      "settings/link_token",
      callback = { isSuccess, response ->
        if (isSuccess) {
          val linkToken = response.data!!.token

          openUri("https://api.octocon.app/auth/link/discord?link_token=$linkToken")
        }
      }
    )
  }

  override fun tryUnlinkDiscord() {
    if (_systemMe.value !is APIState.Success) return
    sendAPIRequest<LinkTokenResponse>(
      Post,
      "settings/unlink_discord"
    )
  }

  override fun tryLinkGoogle(openUri: (String) -> Unit) {
    if (_systemMe.value !is APIState.Success) return
    sendAPIRequest<LinkTokenResponse>(
      Get,
      "settings/link_token",
      callback = { isSuccess, response ->
        if (isSuccess) {
          val linkToken = response.data!!.token

          openUri("https://api.octocon.app/auth/link/google?link_token=$linkToken")
        }
      }
    )
  }

  override fun tryUnlinkEmail() {
    if (_systemMe.value !is APIState.Success) return
    sendAPIRequest(
      Post,
      "settings/unlink_email"
    )
  }

  override fun tryLinkApple(openUri: (String) -> Unit) {
    if (_systemMe.value !is APIState.Success) return
    sendAPIRequest<LinkTokenResponse>(
      Get,
      "settings/link_token",
      callback = { isSuccess, response ->
        if (isSuccess) {
          val linkToken = response.data!!.token

          openUri("https://api.octocon.app/auth/link/apple?link_token=$linkToken")
        }
      }
    )
  }

  override fun tryUnlinkApple() {
    if (_systemMe.value !is APIState.Success) return
    sendAPIRequest(
      Post,
      "settings/unlink_apple"
    )
  }

  override fun updateLocalSystemId(id: String) {
    updateLocalSystem { it.copy(id = id) }
  }

  override fun updateUsername(username: String) {
    val clean = username.trim().ifBlank { "local-guest" }
    updateLocalSystem { it.copy(username = clean) }
  }

  override fun updateDescription(description: String?) {
    updateLocalSystem { it.copy(description = description?.takeIf(String::isNotBlank)) }
  }

  private suspend fun persistSystemAvatar(requestId: Long, bytes: ByteArray, fileName: String): String? =
    avatarWriteMutex.withLock {
      if (requestId != systemAvatarRequestId) return@withLock null
      val timestamp = kotlin.time.Clock.System.now().toEpochMilliseconds()
      val uniqueName = "avatar-$requestId-$timestamp.${fileName.substringAfterLast('.', "webp")}"
      val path = platformUtilities.storeLocalSystemAvatar(bytes, uniqueName) ?: return@withLock null
      if (requestId != systemAvatarRequestId) {
        platformUtilities.deleteLocalAvatar(path)
        return@withLock null
      }
      path.substringBefore('?') + "?v=$timestamp-$requestId"
    }

  override fun setSystemAvatar(bytes: ByteArray, fileName: String, onComplete: (Boolean) -> Unit) {
    val requestId = ++systemAvatarRequestId
    coroutineScope.launch(Dispatchers.IO) {
      val savedPath = persistSystemAvatar(requestId, bytes, fileName)
      withContext(Dispatchers.Main) {
        if (requestId == systemAvatarRequestId && savedPath != null) {
          updateLocalSystem { it.copy(avatarUrl = savedPath) }
          onComplete(true)
        } else if (requestId == systemAvatarRequestId) onComplete(false)
      }
    }
  }

  override fun setSystemAvatarFromImage(
    prepareBytes: suspend () -> ByteArray,
    fileName: String,
    onComplete: (Boolean) -> Unit
  ) {
    val requestId = ++systemAvatarRequestId
    coroutineScope.launch(Dispatchers.IO) {
      val savedPath = runCatching { prepareBytes() }.getOrNull()
        ?.let { persistSystemAvatar(requestId, it, fileName) }
      withContext(Dispatchers.Main) {
        if (requestId == systemAvatarRequestId && savedPath != null) {
          updateLocalSystem { it.copy(avatarUrl = savedPath) }
          onComplete(true)
        } else if (requestId == systemAvatarRequestId) onComplete(false)
      }
    }
  }

  override fun cancelPendingSystemAvatarUpdate() {
    ++systemAvatarRequestId
  }

  override fun removeSystemAvatar() {
    ++systemAvatarRequestId
    updateLocalSystem { it.copy(avatarUrl = null) }
  }

  override fun importPluralKitJson(json: String) {
    coroutineScope.launch(Dispatchers.IO) {
      val result = runCatching {
      val root = globalSerializer.parseToJsonElement(json).jsonObject
      val system = root["system"]?.jsonObject ?: root
      fun text(obj: kotlinx.serialization.json.JsonObject, key: String): String? =
        obj[key]?.jsonPrimitive?.contentOrNull
      fun list(obj: kotlinx.serialization.json.JsonObject, key: String) =
        obj[key]?.jsonArray ?: kotlinx.serialization.json.JsonArray(emptyList())
      val members = list(system, "members").ifEmpty { list(root, "members") }
      val groups = list(system, "groups").ifEmpty { list(root, "groups") }
      val switches = list(system, "switches").ifEmpty { list(root, "switches") }
      val altersNow = (_alters.value as? APIState.Success)?.data.orEmpty().toMutableList()
      val tagsNow = (_tags.value as? APIState.Success)?.data.orEmpty().toMutableList()
      val frontsNow = (_fronts.value as? APIState.Success)?.data.orEmpty().toMutableList()
      val memberMap = platformUtilities.readLocalData("octocon-pk-member-map.json")
        ?.let { runCatching { globalSerializer.decodeFromString<Map<String, Int>>(it) }.getOrNull() }
        .orEmpty().toMutableMap()
      val imported = platformUtilities.readLocalData("octocon-pk-imported.json")
        ?.let { runCatching { globalSerializer.decodeFromString<Set<String>>(it) }.getOrNull() }
        .orEmpty().toMutableSet()
      var added = 0
      members.forEach { item ->
        val obj = item.jsonObject
        val pkId = text(obj, "id") ?: return@forEach
        val name = (text(obj, "display_name") ?: text(obj, "name"))?.takeIf { it.isNotBlank() } ?: return@forEach
        val rawColor = text(obj, "color")
        val color = rawColor?.let { if (it.startsWith("#")) it else "#$it" }?.takeIf { it.matches(Regex("#[0-9A-Fa-f]{6}")) }
        val mappedId = memberMap[pkId]?.takeIf { mapped -> altersNow.any { it.id == mapped } }
        val id = mappedId ?: nextAlterId()
        val now = kotlin.time.Clock.System.now()
        val alter = MyAlter(
          color = color, description = text(obj, "description"), fields = emptyList(),
          id = id, name = name, pronouns = text(obj, "pronouns"),
          securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE,
          insertedAt = now, updatedAt = now, userID = "local-guest"
        )
        val oldIndex = altersNow.indexOfFirst { it.id == id }
        if (oldIndex >= 0) altersNow[oldIndex] = alter else altersNow.add(alter)
        memberMap[pkId] = id
        imported.add("member:$pkId")
        added++
      }
      groups.forEach { item ->
        val obj = item.jsonObject
        val pkId = text(obj, "id") ?: return@forEach
        val name = (text(obj, "display_name") ?: text(obj, "name"))?.takeIf { it.isNotBlank() } ?: return@forEach
        val now = kotlin.time.Clock.System.now()
        val groupMembers = list(obj, "members").mapNotNull { it.jsonPrimitive.contentOrNull?.let(memberMap::get) }
        val rawColor = text(obj, "color")
        val color = rawColor?.let { if (it.startsWith("#")) it else "#$it" }?.takeIf { it.matches(Regex("#[0-9A-Fa-f]{6}")) }
        tagsNow.removeAll { it.id == "pk-group-$pkId" }
        tagsNow.add(MyTag(
          id = "pk-group-$pkId", name = name, color = color, description = text(obj, "description"),
          userId = "local-guest", alters = groupMembers.distinct(),
          securityLevel = app.octocon.app.api.model.SecurityLevel.PRIVATE,
          insertedAt = now, updatedAt = now
        ))
        imported.add("group:$pkId")
      }
      val switchData = switches.mapNotNull { item ->
        val obj = item.jsonObject
        val timestamp = text(obj, "timestamp") ?: text(obj, "created") ?: return@mapNotNull null
        val instant = runCatching { Instant.parse(timestamp) }.getOrNull() ?: return@mapNotNull null
        val ids = list(obj, "members").mapNotNull { it.jsonPrimitive.contentOrNull }
        val pkId = text(obj, "id") ?: "$timestamp:${ids.joinToString(",")}"
        Triple(pkId, instant, ids)
      }.sortedBy { it.second }
      switchData.forEachIndexed { index, entry ->
        val end = switchData.getOrNull(index + 1)?.second
        entry.third.forEachIndexed memberLoop@{ memberIndex, pkId ->
          val alterId = memberMap[pkId] ?: return@memberLoop
          val alter = altersNow.find { it.id == alterId } ?: return@memberLoop
          val front = MyFront(
            id = "pk-front-${entry.first}-$alterId", alterID = alterId,
            timeStart = entry.second, timeEnd = end, userID = "local-guest"
          )
          frontsNow.removeAll { it.front.id == front.id }
          frontsNow.add(MyFrontItem(
            alter = BareAlter(id = alter.id, avatarUrl = null, color = alter.color, name = alter.name, pronouns = alter.pronouns, pinned = alter.pinned),
            front = front, primary = memberIndex == 0
          ))
        }
        imported.add("switch:${entry.first}")
      }
      _alters.tryEmit(APIState.Success(altersNow))
      _tags.tryEmit(APIState.Success(tagsNow))
      _fronts.tryEmit(APIState.Success(frontsNow))
      _loadedAlters.value = altersNow.associate { it.id to APIState.Success(it) }
      persistLocalAlters()
      persistLocalTags()
      persistLocalFronts()
      platformUtilities.writeLocalData("octocon-pk-member-map.json", globalSerializer.encodeToString(memberMap))
      platformUtilities.writeLocalData("octocon-pk-imported.json", globalSerializer.encodeToString(imported))
      frontsNow.filter { it.primary }.lastOrNull()?.front?.alterID?.let(::setPrimaryFront)
      added
      }
      val importedCount = result.getOrElse { error ->
        val detail = error.message ?: "ошибка формата"
        withContext(Dispatchers.Main) {
          platformUtilities.showAlert("Не удалось импортировать JSON: $detail")
        }
        return@launch
      }
      if (importedCount > 0) {
        withContext(Dispatchers.Main) {
          platformUtilities.showAlert("Импортировано альтеров: $importedCount")
        }
      }
    }
  }

  override fun importSP(spToken: String) =
    sendAPIRequest(
      Post,
      "settings/import-sp",
      buildRequestBody(
        mapOf(
          "token" to globalSerializer.encodeToJsonElement(spToken)
        )
      )
    )

  override fun importPK(pkToken: String) =
    sendAPIRequest(
      Post,
      "settings/import-pk",
      buildRequestBody(
        mapOf(
          "token" to globalSerializer.encodeToJsonElement(pkToken)
        )
      )
    )

  override fun deleteAccount() =
    sendAPIRequest(
      Post,
      "settings/delete-account"
    )

  override fun wipeAlters() =
    sendAPIRequest(
      Post,
      "settings/wipe-alters"
    )

  /* --------------- UTILS --------------- */

  private fun buildRequestBody(params: Map<String, JsonElement>): String {
    return globalSerializer.encodeToString(params)
  }

  fun sendAPIRequest(
    method: HttpMethod,
    path: String,
    body: String = "",
  ) =
    sendAPIRequest<JsonElement>(method, path, body)

  inline fun <reified ResponseType> sendAPIRequest(
    method: HttpMethod,
    path: String,
    body: String = "",
    noinline callback: ((Boolean, APIResponse<ResponseType>) -> Unit)? = null
  ) {
    // Guest mode is intentionally network-isolated. Endpoint calls are ignored;
    // local guest state is initialized by loadClient().
    return
  }

  inline fun launchIO(crossinline block: suspend CoroutineScope.() -> Unit) =
    coroutineScope.launch(ioDispatcher) {
      block()
    }

  private suspend inline fun HttpResponse.emitError(): HttpResponse {
    if (!this.status.isSuccess()) {
      _errorFlow.emit(this.body<APIResponse<Nothing>>().error!!)
    }
    return this
  }

  inline fun <reified ResponseType> responseFromAdapterMessage(message: String): Pair<Boolean, APIResponse<ResponseType>> {
    val response = globalSerializer.decodeFromString<SocketAdapterResponse>(message)
    if (response.body.isEmpty()) {
      return (true to APIResponse(null, null))
    }
    val isSuccess = response.status in 200 until 300
    return (isSuccess to globalSerializer.decodeFromString<APIResponse<ResponseType>>(response.body))
  }
}