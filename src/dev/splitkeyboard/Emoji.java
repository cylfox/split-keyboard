package dev.splitkeyboard;

import android.graphics.Paint;
import java.util.ArrayList;
import java.util.List;

final class Emoji {
    static final String[] TABS = {"🕘", "😀", "👍", "🐻", "🍔", "⚽", "🚗", "💡", "❤️", "🏁"};

    private static final String[] SETS = {
        "",
        "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 🤥 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🤧 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👹 👺 👻 👽 👾 🤖 😺 😸 😹 😻 😼 😽 🙀 😿 😾 🙈 🙉 🙊",
        "👍 👎 👋 🤚 ✋ 🖖 👌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💅 🤳 💪 👂 👃 🧠 👀 👅 👄 👶 👦 👧 👨 👩 🧓 👴 👵 🙅 🙆 💁 🙋 🙇 🤦 🤷 👮 🕵️ 💂 👷 🤴 👸 🦸 🦹 🧙 🧚 🧛 🧜 🧝 🧟 💃 🕺 🚶 🏃 👫 👪 💏 💑",
        "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🕷️ 🦂 🐢 🐍 🦎 🐙 🦑 🦐 🦀 🐡 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐆 🦓 🦍 🐘 🦏 🐪 🦒 🐂 🐎 🐑 🐐 🦌 🐕 🐈 🐓 🦃 🕊️ 🐇 🐁 🐿️ 🦔 🌵 🎄 🌲 🌳 🌴 🌱 🌿 ☘️ 🍀 🍁 🍂 🍄 🌹 🌷 🌸 🌻 🌞 🌙 ⭐ 🌟 ✨ ⚡ 🔥 🌈 ☀️ ☁️ 🌧️ ❄️ ⛄ 💧 🌊",
        "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥒 🌶️ 🌽 🥕 🧄 🧅 🥔 🥐 🍞 🥖 🧀 🥚 🍳 🥞 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🌮 🌯 🥗 🥘 🍝 🍜 🍲 🍣 🍱 🍤 🍚 🍦 🍩 🍪 🎂 🍰 🧁 🍫 🍬 🍭 🍿 🥛 ☕ 🍵 🍶 🍺 🍻 🥂 🍷 🥃 🍸 🍹 🧉 🧊",
        "⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🏒 🥅 ⛳ 🏹 🎣 🥊 🥋 🎽 🛹 ⛸️ 🎿 🏂 🏋️ 🤸 🤺 🏇 🧘 🏄 🏊 🚴 🏆 🥇 🥈 🥉 🏅 🎫 🎪 🎭 🎨 🎬 🎤 🎧 🎹 🥁 🎷 🎺 🎸 🎻 🎲 ♟️ 🎯 🎳 🎮 🕹️ 🎰 🧩 🎉 🎊 🎈 🎁 🎃",
        "🚗 🚕 🚙 🚌 🏎️ 🚓 🚑 🚒 🚚 🚜 🛴 🚲 🛵 🏍️ 🚨 🚃 🚆 🚇 ✈️ 🛫 🛬 🚀 🛸 🚁 ⛵ 🚤 🚢 ⚓ ⛽ 🚧 🚦 🗺️ 🗿 🗽 🗼 🏰 🏯 🎡 🎢 🎠 ⛲ 🏖️ 🏝️ 🌋 ⛰️ 🏔️ ⛺ 🏠 🏡 🏭 🏢 🏥 🏦 🏨 🏪 🏫 ⛪ 🕌 🌅 🌄 🌇 🌃 🌉 🌌",
        "⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💾 💿 📷 🎥 📞 📺 📻 ⏰ ⌛ ⏳ 🔋 🔌 💡 🔦 🕯️ 💸 💵 💰 💳 💎 ⚖️ 🔧 🔨 ⚒️ 🛠️ ⚙️ 🧲 💣 🔪 🗡️ ⚔️ 🛡️ 🔮 🔭 🔬 💊 💉 🧬 🌡️ 🧹 🚽 🛁 🔑 🚪 🛏️ 🧸 🛒 ✉️ 📦 📜 📄 📅 📈 📉 📋 📁 📰 📚 📖 🔖 🔗 📎 📐 ✂️ 📌 📍 ✏️ 🖊️ 🔍 🔒 🔓",
        "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 💕 💞 💓 💗 💖 💘 💝 💯 💢 💥 💫 💦 💨 💬 💭 💤 ✅ ❌ ❎ ❓ ❔ ❕ ❗ ‼️ ⁉️ ⚠️ 🚫 ⛔ 🔞 ♻️ 🔱 ➕ ➖ ➗ ✖️ ♾️ 💲 ™️ ©️ ®️ ✔️ ☑️ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟥 🟧 🟨 🟩 🟦 🟪 ⬛ ⬜ 🔺 🔻 🔔 🔕 🎵 🎶 ⬆️ ➡️ ⬇️ ⬅️ ↩️ ↪️ 🔄 ▶️ ⏸️ ⏹️ ⏩ ⏪ 🆗 🆕 🆒 🆓 ♠️ ♥️ ♦️ ♣️",
        "🏁 🚩 🎌 🏴 🏳️ 🏳️‍🌈 🏴‍☠️ 🇪🇸 🇲🇽 🇦🇷 🇨🇴 🇨🇱 🇵🇪 🇻🇪 🇺🇾 🇪🇨 🇧🇴 🇵🇾 🇨🇷 🇨🇺 🇩🇴 🇬🇹 🇭🇳 🇳🇮 🇵🇦 🇵🇷 🇸🇻 🇬🇧 🇺🇸 🇨🇦 🇦🇺 🇮🇪 🇳🇿 🇪🇺 🇫🇷 🇩🇪 🇮🇹 🇵🇹 🇧🇷 🇳🇱 🇧🇪 🇨🇭 🇦🇹 🇸🇪 🇳🇴 🇩🇰 🇫🇮 🇵🇱 🇬🇷 🇺🇦 🇹🇷 🇯🇵 🇰🇷 🇨🇳 🇮🇳 🇿🇦 🇲🇦 🇪🇬"
    };

    private static final String[][] CACHE = new String[SETS.length][];

    /** The emoji of a tab that this device can draw. */
    static synchronized String[] set(int tab) {
        if (CACHE[tab] == null) {
            List<String> out = new ArrayList<>();
            Paint p = new Paint();
            for (String e : SETS[tab].split(" ")) if (!e.isEmpty() && p.hasGlyph(e)) out.add(e);
            CACHE[tab] = out.toArray(new String[0]);
        }
        return CACHE[tab];
    }

    static void warm() {
        Thread t = new Thread(() -> { for (int i = 1; i < SETS.length; i++) set(i); }, "emoji");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
}
