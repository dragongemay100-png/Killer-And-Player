package net.killerandplayer.game;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * مدير الحالة الأساسي لجولة واحدة.
 *
 * مسؤول حاليًا عن:
 * - حفظ مرحلة الجولة.
 * - حفظ الوقت المتبقي بالثواني.
 * - حفظ هوية القاتل وأدوار المشاركين.
 *
 * ملاحظة: اختيار القاتل عشوائيًا، عرض العداد على الشاشة، توزيع الجوائز،
 * قواعد القتل، وربط HardLife ستضاف في مراحل لاحقة.
 * لا تجعل هذا الكلاس يعتمد على NPC الاختبار؛ يجب أن يظل المود الأساسي مستقلًا.
 */
public final class RoundManager {

    /** المرحلة الحالية للجولة؛ تبدأ الجولة دائمًا بحالة الانتظار. */
    private RoundPhase phase = RoundPhase.WAITING;

    /** الوقت المتبقي بالثواني، وليس بالدقائق. */
    private long remainingSeconds;

    /** UUID الخاص باللاعب الذي يحمل دور القاتل حاليًا. */
    private UUID killerId;

    /** ربط UUID كل مشارك بدوره داخل الجولة مع الحفاظ على ترتيب الإضافة. */
    private final Map<UUID, GameRole> roles = new LinkedHashMap<>();

    /** يرجع مرحلة الجولة الحالية. */
    public RoundPhase getPhase() {
        return phase;
    }

    /** يرجع الوقت المتبقي بالثواني لاستخدامه لاحقًا في عداد الشاشة. */
    public long getRemainingSeconds() {
        return remainingSeconds;
    }

    /** يرجع UUID القاتل، أو null إذا لم يتم تعيين قاتل. */
    public UUID getKillerId() {
        return killerId;
    }

    /**
     * يرجع نسخة للقراءة فقط من أدوار المشاركين.
     * يمنع الأنظمة الأخرى من تعديل خريطة الأدوار مباشرة.
     */
    public Map<UUID, GameRole> getRoles() {
        return Collections.unmodifiableMap(roles);
    }

    /** يرجع دور لاعب محدد؛ NONE إذا لم يكن مسجلًا في الجولة. */
    public GameRole getRole(UUID playerId) {
        return roles.getOrDefault(playerId, GameRole.NONE);
    }

    /** يفحص هل الجولة تعمل حاليًا. */
    public boolean isRunning() {
        return phase == RoundPhase.RUNNING;
    }

    /**
     * يبدأ عداد الجولة.
     *
     * @param durationSeconds مدة الجولة بالثواني (3600 لساعة أو 5400 لساعة ونصف).
     * @return true إذا بدأ العداد، وfalse إذا كانت الجولة تعمل أو كانت المدة غير صالحة.
     *
     * تعيين أدوار اللاعبين سيتم في نظام بدء الجولة في مرحلة لاحقة.
     */
    public boolean start(long durationSeconds) {
        if (phase == RoundPhase.RUNNING || durationSeconds <= 0) {
            return false;
        }

        remainingSeconds = durationSeconds;
        phase = RoundPhase.RUNNING;
        return true;
    }

    /**
     * يجب استدعاء هذه الدالة مرة كل ثانية من تكامل Server Tick.
     * عند وصول العداد إلى صفر تنتهي الجولة تلقائيًا.
     */
    public void tickSecond() {
        if (phase != RoundPhase.RUNNING) {
            return;
        }

        if (remainingSeconds > 0) {
            remainingSeconds--;
        }

        if (remainingSeconds == 0) {
            finish();
        }
    }

    /**
     * يعيّن لاعبًا كقاتل ويحدّث دوره في خريطة المشاركين.
     * اختيار اللاعب عشوائيًا والتحقق من أهلية المشاركين مسؤولية نظام بدء الجولة.
     */
    public void setKiller(UUID playerId) {
        killerId = playerId;
        if (playerId != null) {
            roles.put(playerId, GameRole.KILLER);
        }
    }

    /** يعيّن لاعبًا كمواطن بشرط ألا يكون هو القاتل الحالي. */
    public void setCitizen(UUID playerId) {
        if (playerId != null && !playerId.equals(killerId)) {
            roles.put(playerId, GameRole.CITIZEN);
        }
    }

    /**
     * يحذف مشاركًا من الجولة.
     * إذا كان المشارك هو القاتل، يتم تصفير هوية القاتل أيضًا.
     */
    public void removeParticipant(UUID playerId) {
        roles.remove(playerId);
        if (playerId != null && playerId.equals(killerId)) {
            killerId = null;
        }
    }

    /** ينهي الجولة ويوقف العداد. */
    public void finish() {
        phase = RoundPhase.FINISHED;
        remainingSeconds = 0;
    }

    /** يعيد مدير الجولة إلى حالته الأصلية استعدادًا لجولة جديدة. */
    public void reset() {
        phase = RoundPhase.WAITING;
        remainingSeconds = 0;
        killerId = null;
        roles.clear();
    }
}
