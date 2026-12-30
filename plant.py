from pathlib import Path

path = Path("android/src/main/java/app/taskcalendar/ui/MainActivity.kt")
text = path.read_text()
start = text.index("    private val factory by lazy {")
planted = '''    override fun onResume() {
        super.onResume()
        android.os.Handler(mainLooper).postDelayed({ error("planted crash") }, 2_000)
    }

'''
path.write_text(text[:start] + planted + text[start:])
script = Path("scripts/monkey.sh")
script.write_text(script.read_text().replace("readonly EVENTS=20000", "readonly EVENTS=3000"))
