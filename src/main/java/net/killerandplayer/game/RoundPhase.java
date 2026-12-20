package net.killerandplayer.game;

/**
 * مراحل الجولة الأساسية:
 *
 * WAITING  = لا توجد جولة نشطة ويمكن تجهيز المشاركين.
 * RUNNING  = الجولة بدأت والعداد يعمل.
 * FINISHED = الجولة انتهت بسبب انتهاء الوقت أو استدعاء الإنهاء.
 */
public enum RoundPhase {
    WAITING,
    RUNNING,
    FINISHED
}
