package dev.reroute.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Offline CN-ROM menu glossary mapping English names to Chinese OriginOS/ColorOS menu strings. */
public final class FirmwareTerms {
    public final String en;
    public final String zh;
    private final String index;

    private FirmwareTerms(String en, String zh, String aliases) {
        this.en = en;
        this.zh = zh;
        this.index = key(en + " " + zh + " " + aliases);
    }

    private static String key(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", "");
    }

    public static List<FirmwareTerms> search(String query) {
        String q = key(query == null ? "" : query);
        ArrayList<FirmwareTerms> matches = new ArrayList<>();
        if (q.isEmpty() && query != null && !query.trim().isEmpty()) return matches;
        if (q.isEmpty()) return java.util.Arrays.asList(ALL.clone());
        for (FirmwareTerms term : ALL) {
            if (q.equals(key(term.zh)) || q.equals(key(term.en))) {
                return java.util.Collections.singletonList(term);
            }
            if (term.index.contains(q)) matches.add(term);
        }
        return matches;
    }

    private static final FirmwareTerms[] ALL = {
        new FirmwareTerms("Autostart", "自启动", "自启动管理 开机启动 启动管理 boot startup"),
        new FirmwareTerms("Background activity", "允许后台活动", "后台运行 允许后台运行 keep alive background"),
        new FirmwareTerms("High background power usage", "后台耗电管理", "后台高耗电 允许后台耗电 battery drain power"),
        new FirmwareTerms("Notifications", "通知管理", "允许通知 应用通知 push alerts"),
        new FirmwareTerms("Google Basic Services", "谷歌基础服务", "Google基础服务 gms google play"),
        new FirmwareTerms("App language", "应用语言", "languages locale"),
        new FirmwareTerms("Default apps", "默认应用", "默认应用管理 browser launcher"),
        new FirmwareTerms("Open supported links", "打开链接", "默认打开 打开支持的链接 deep links"),
        new FirmwareTerms("Associated startup", "关联启动", "mutual launch linked start"),
        new FirmwareTerms("Display pop-ups in background", "后台弹出界面", "后台弹窗 background window"),
        new FirmwareTerms("Display over other apps", "悬浮窗", "显示在其他应用的上层 overlay floating window"),
        new FirmwareTerms("Lock screen notifications", "锁屏通知", "lockscreen alerts"),
        new FirmwareTerms("Floating notification banners", "悬浮通知", "横幅通知 heads up banner"),
        new FirmwareTerms("App icon badges", "桌面角标", "应用角标 unread counter dot"),
        new FirmwareTerms("Do Not Disturb", "勿扰模式", "专注模式 silent focus mode"),
        new FirmwareTerms("Background data", "后台联网", "后台数据 mobile data network"),
        new FirmwareTerms("Data Saver", "省流量模式", "流量节省 restrict data"),
        new FirmwareTerms("Battery Saver", "省电模式", "power saving eco mode"),
        new FirmwareTerms("Unrestricted", "无限制", "不限制 no restriction doze"),
        new FirmwareTerms("Battery", "电池", "power usage charging"),
        new FirmwareTerms("Permission management", "权限管理", "应用权限 access control"),
        new FirmwareTerms("App management", "应用管理", "应用与权限 installed apps"),
        new FirmwareTerms("Accessibility", "无障碍", "无障碍服务 gesture service"),
        new FirmwareTerms("Digital assistant app", "数字助理应用", "智能助手 语音助手 Jovi 小布助手 gemini"),
        new FirmwareTerms("Power button", "电源键", "长按电源键 side key hold"),
        new FirmwareTerms("Language & region", "语言与地区", "语言和地区 系统语言 locale"),
        new FirmwareTerms("English", "英语", "english language"),
        new FirmwareTerms("Auto-sync", "自动同步", "账号与同步 帐号与同步 accounts contacts"),
        new FirmwareTerms("Split screen", "分屏", "multi window"),
        new FirmwareTerms("App clone", "应用分身", "dual app twin clone"),
        new FirmwareTerms("System navigation", "手势导航", "系统导航 gestures nav bar"),
        new FirmwareTerms("Screen refresh rate", "屏幕刷新率", "120hz display hz"),
        new FirmwareTerms("Developer options", "开发者选项", "dev settings build number"),
        new FirmwareTerms("Wireless debugging", "无线调试", "shizuku wifi adb"),
        new FirmwareTerms("USB debugging", "USB调试", "adb cable debug"),
        new FirmwareTerms("System update", "系统更新", "软件更新 ota firmware"),
        new FirmwareTerms("About phone", "关于手机", "版本信息 device info"),
        new FirmwareTerms("Allow", "允许", "grant permit"),
        new FirmwareTerms("Deny", "禁止", "拒绝 不允许 block reject"),
        new FirmwareTerms("Confirm", "确定", "确认 完成 ok done"),
        new FirmwareTerms("Cancel", "取消", "dismiss abort")
    };
}
