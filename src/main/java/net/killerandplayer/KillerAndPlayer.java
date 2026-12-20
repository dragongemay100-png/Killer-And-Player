package net.killerandplayer;

import net.fabricmc.api.ModInitializer;
import net.killerandplayer.game.RoundManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * نقطة البداية الرئيسية للمود.
 * Fabric يشغّل onInitialize عند تحميل المود على السيرفر أو العالم.
 *
 * ملاحظة مهمة:
 * لا نضع كود الـNPC التجريبي هنا؛ يجب أن يظل منفصلًا حتى يمكن حذفه
 * لاحقًا دون التأثير على نظام اللعب الجماعي الأساسي.
 */
public final class KillerAndPlayer implements ModInitializer {

    /** المعرّف الداخلي للمود، ويجب أن يطابق id داخل fabric.mod.json. */
    public static final String MOD_ID = "killerandplayer";

    /** نظام تسجيل الرسائل والأخطاء في سجل اللعبة (latest.log). */
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** مدير الجولة الأساسي؛ يحتفظ بحالة الجولة وأدوار اللاعبين والوقت. */
    private static final RoundManager ROUND_MANAGER = new RoundManager();

    /** يتم استدعاؤها تلقائيًا عند تحميل المود. */
    @Override
    public void onInitialize() {
        LOGGER.info("Killer & Player foundation loaded.");
    }

    /** إتاحة مدير الجولة لباقي أنظمة المود بدل إنشاء نسخ متعددة منه. */
    public static RoundManager getRoundManager() {
        return ROUND_MANAGER;
    }
}
