import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.HandlerThread
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import com.android.systemui.shared.system.ActivityManagerWrapper

@SuppressLint("StaticFieldLeak")
object LawnchairLockedStateController {

    private const val TAG = "LawnchairLockedStateController"
    private const val RECENT_TASK_LOCKED_LIST = "com_android_systemui_recent_task_lockd_list"
    private const val RECENT_TASK_LOCKED_LIST_BK = "com_android_systemui_recent_task_locked_bk"
    private const val TASK_LOCK_LIST_KEY = "task_lock_list"
    const val TASK_LOCK_LIST_KEY_WITH_USERID = "task_lock_list_with_userid"
    const val TASK_LOCK_STATE = "tasklockstate"

    private var isReloaded = false
    private var reloadCount = 0

    private lateinit var applicationContext: Context
    private val backgroundThread: HandlerThread by lazy {
        HandlerThread("Recents-LawnchairLockedStateController", 10)
    }
    private val backgroundThreadHandler: Handler by lazy {
        Handler(backgroundThread.looper)
    }
    private var lockedListWithUserId: MutableSet<String> = HashSet()
    private var lockedPackageNameListWithUserId: MutableList<String> = ArrayList()
    private val sharedPreferences: SharedPreferences by lazy {
        applicationContext.getSharedPreferences(TASK_LOCK_STATE, Context.MODE_PRIVATE)
    }

    @Synchronized
    fun initialize(context: Context): LawnchairLockedStateController {
        if (!this::applicationContext.isInitialized) {
            this.applicationContext = context.applicationContext ?: context
            if (!backgroundThread.isAlive) {
                backgroundThread.start()
            }
            initializePackageNameList(false)
        }
        return this
    }

    private fun initializePackageNameList(forceInitialization: Boolean) {
        if (isReloaded && forceInitialization) return

        val packageName = applicationContext.packageName
        if (packageName.isNullOrEmpty() || !packageName.contains("launcher")) return

        val storedSet = sharedPreferences.getStringSet(TASK_LOCK_LIST_KEY_WITH_USERID, null)
        lockedListWithUserId = if (storedSet != null) HashSet(storedSet) else HashSet()
        lockedPackageNameListWithUserId = ArrayList()

        if (lockedListWithUserId.isEmpty() &&
            getLockedListFromProvider(
                ActivityManagerWrapper.getInstance().currentUserId,
            )
        ) {
            buildPackageNameList()
        } else {
            buildPackageNameList()
            isReloaded = true
        }

        writeToProvider()
        if (++reloadCount > 5) isReloaded = true
    }

    private fun buildPackageNameList() {
        lockedPackageNameListWithUserId.clear()
        lockedListWithUserId.forEach { str ->
            val slashIdx = str.indexOf('/')
            val hashIdx = str.lastIndexOf('#')
            if (slashIdx > 0 && hashIdx > slashIdx) {
                val pkg = str.substring(0, slashIdx)
                val userStr = str.substring(hashIdx + 1).removeSuffix("}")
                if (userStr.isNotEmpty()) {
                    val entry = appendUserWithoutBrace(pkg, userStr)
                    if (!lockedPackageNameListWithUserId.contains(entry)) {
                        lockedPackageNameListWithUserId.add(entry)
                    }
                }
            }
        }
    }

    @Synchronized
    fun setTaskLockState(taskIdentifier: String, lockState: Boolean, userId: Int) {
        val userIdStr = userId.toString()
        val appendUserWithBrace = appendUserWithBrace(taskIdentifier, userIdStr)
        val packageName = taskIdentifier.substringBefore("/")
        val packageNameWithUser = appendUserWithoutBrace(packageName, userIdStr)

        if (lockState) {
            lockedListWithUserId.add(appendUserWithBrace)
            if (!lockedPackageNameListWithUserId.contains(packageNameWithUser)) {
                lockedPackageNameListWithUserId.add(packageNameWithUser)
            }
        } else {
            lockedListWithUserId.remove(appendUserWithBrace)
            lockedPackageNameListWithUserId.remove(packageNameWithUser)
        }

        sharedPreferences.edit()
            .putStringSet(TASK_LOCK_LIST_KEY_WITH_USERID, HashSet(lockedListWithUserId))
            .apply()

        writeToProvider()

        if (!isReloaded) {
            try {
                val recentTaskLockedListBk =
                    Settings.System.getStringForUser(
                        applicationContext.contentResolver,
                        RECENT_TASK_LOCKED_LIST_BK,
                        ActivityManagerWrapper.getInstance().currentUserId,
                    )
                if (recentTaskLockedListBk == null) {
                    Settings.System.putStringForUser(
                        applicationContext.contentResolver,
                        RECENT_TASK_LOCKED_LIST_BK,
                        "done",
                        ActivityManagerWrapper.getInstance().currentUserId,
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "setTaskLockState provider sync skipped: ${e.message}")
            }
        }
    }

    @Synchronized
    fun hasLockedTasks(): Boolean = lockedListWithUserId.isNotEmpty()

    @Synchronized
    fun getTaskLockState(taskIdentifier: String, userId: Int): Boolean {
        return lockedListWithUserId.contains(appendUserWithBrace(taskIdentifier, userId.toString()))
    }

    // TODO Implement this, when the app is uninstalled
    fun removeTaskLockState(taskIdentifier: String, userId: Int) {
        if (userId != -1) {
            backgroundThreadHandler.post {
                val user = UserHandle.getUserId(userId)
                val userString = "{$taskIdentifier/"
                Log.d(TAG, "uninstall Lock task , $taskIdentifier, $user")
                val arrayList = synchronized(this) { ArrayList(lockedListWithUserId) }
                val size = arrayList.size
                for (i in 0 until size) {
                    val userTask = arrayList[i]
                    if (userTask.startsWith(userString) && userTask.endsWith("$user}")) {
                        setTaskLockState(removeUserWithBrace(userTask), false, user)
                    }
                }
            }
        }
    }

    @Synchronized
    fun isTaskLocked(taskIdentifier: String): Boolean {
        return lockedPackageNameListWithUserId.contains(taskIdentifier)
    }

    private fun appendUserWithoutBrace(input: String, userId: String): String {
        return input.replace("{", "") + "#$userId"
    }

    private fun appendUserWithBrace(input: String, userId: String): String {
        return input.replace("}", "") + "#$userId}"
    }

    private fun removeUserWithBrace(input: String): String {
        return input.substring(0, input.lastIndexOf("#")) + "}"
    }

    private fun writeToProvider() {
        val sb = StringBuilder()
        lockedListWithUserId.forEach { taskIdentifier ->
            sb.append(taskIdentifier)
        }
        writeLockedListToProvider(
            sb.toString(),
            ActivityManagerWrapper.getInstance().currentUserId,
        )
    }

    private fun getLockedListFromProvider(userId: Int): Boolean {
        try {
            val str = Settings.System.getStringForUser(
                applicationContext.contentResolver,
                RECENT_TASK_LOCKED_LIST_BK,
                userId,
            )
            if (str.isNullOrEmpty() || "done" == str) {
                isReloaded = true
                return false
            }
            val split = str.split("}").filter { it.isNotBlank() && it.contains("/") && it.contains("#") }
            if (split.isEmpty()) {
                isReloaded = true
                return false
            }
            lockedListWithUserId.addAll(split.map { "$it}" })
            sharedPreferences.edit()
                .putStringSet(TASK_LOCK_LIST_KEY_WITH_USERID, HashSet(lockedListWithUserId))
                .apply()
            Settings.System.putStringForUser(
                applicationContext.contentResolver,
                RECENT_TASK_LOCKED_LIST_BK,
                "done",
                userId,
            )
            isReloaded = true
            return true
        } catch (e: Exception) {
            Log.w(TAG, "getLockedListFromProvider skipped: ${e.message}")
            isReloaded = true
            return false
        }
    }

    private fun writeLockedListToProvider(str: String, userId: Int) {
        backgroundThreadHandler.post {
            try {
                Settings.System.putStringForUser(
                    applicationContext.contentResolver,
                    RECENT_TASK_LOCKED_LIST,
                    str,
                    userId,
                )
            } catch (e: Exception) {
                Log.w(TAG, "writeLockedListToProvider skipped: ${e.message}")
            }
        }
    }
}
