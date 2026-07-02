// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
// Usage: verifyOnly <signed.json> — proves verify pass/fail without rendering.
package spike

fun main(args: Array<String>) {
    if (args.isEmpty()) { System.err.println("usage: verifyOnly <signed.json>"); kotlin.system.exitProcess(2) }
    val d = loadVerifiedDescriptor(args[0])
    println("VERIFY-ONLY: descriptor for '${d.appId}' is authentic and schema-valid.")
}
