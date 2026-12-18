package africa.wano.nativeapp

/** Touch/screen tracing for the test emulator only: off in every normal install, switched on by the test launch (--ez wano_dbg true). */
object Dbg {
    @Volatile var on = false
    fun i(msg: String) { if (on) android.util.Log.i("WANOTAP", msg) }
}
