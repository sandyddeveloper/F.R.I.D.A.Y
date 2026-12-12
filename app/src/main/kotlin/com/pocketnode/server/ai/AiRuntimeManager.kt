package com.pocketnode.server.ai

import com.pocketnode.server.PocketNodeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class AiRuntimeManager {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile var status: String = "idle"
    private set

  @Volatile var stage: String = "Ready to initialize ai-server/"
    private set

  private var ollamaProc: Process? = null
  private var gatewayProc: Process? = null
  private val runtimeConfig = OllamaRuntimeConfig()

  fun aiRootDir(): File = File(PocketNodeApp.instance.activeWorkspaceDir(), "ai-server").apply { mkdirs() }
  fun binDir(): File = File(aiRootDir(), "bin").apply { mkdirs() }
  fun rootfsDir(): File = File(aiRootDir(), "rootfs").apply { mkdirs() }
  fun modelsDir(): File = File(aiRootDir(), "models").apply { mkdirs() }
  fun gatewayDir(): File = File(aiRootDir(), "gateway").apply { mkdirs() }
  fun logsDir(): File = File(aiRootDir(), "logs").apply { mkdirs() }
  fun tmpDir(): File = File(aiRootDir(), "tmp").apply { mkdirs() }

  fun isOllamaRunning(): Boolean = ollamaProc?.isAlive == true
  fun isGatewayRunning(): Boolean = gatewayProc?.isAlive == true

  fun ensureInitializedAndStart() {
    if (status == "bootstrapping" || (isOllamaRunning() && isGatewayRunning())) return
    scope.launch {
      try {
        status = "bootstrapping"
        stage = "Preparing ai-server/ workspace..."
        prepareFoldersAndGatewayAssets()
        prepareBundledProotLibs()

        val rootfsFlag = File(rootfsDir(), ".ubuntu_ready")
        val ollamaBin = File(binDir(), "ollama")

        if (!rootfsFlag.exists()) {
          stage = "Downloading Ubuntu 24.04 arm64..."
          val tgz = File(aiRootDir(), "ubuntu-base.tar.gz")
          downloadFile(
            "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.3-base-arm64.tar.gz",
            tgz
          )
          stage = "Extracting Ubuntu arm64 rootfs..."
          TarGzExtractor.extract(tgz, rootfsDir())
          tgz.delete()
          File(rootfsDir(), "etc/resolv.conf").apply {
            parentFile?.mkdirs()
            writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\n")
          }
          File(rootfsDir(), "etc/apt/apt.conf.d/99proot").apply {
            parentFile?.mkdirs()
            writeText("APT::Sandbox::User \"root\";\n")
          }
          stage = "Installing Python3, FastAPI & Uvicorn..."
          runInProot("DEBIAN_FRONTEND=noninteractive apt-get update && (DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends python3 python3-fastapi python3-uvicorn python3-httpx ca-certificates || (DEBIAN_FRONTEND=noninteractive dpkg --configure -a && DEBIAN_FRONTEND=noninteractive apt-get install -f -y))")
          rootfsFlag.writeText("ok")
        }

        if (!ollamaBin.exists()) {
          stage = "Downloading Ollama arm64 engine..."
          val oTgz = File(aiRootDir(), "ollama.tgz")
          downloadFile(
            "https://github.com/ollama/ollama/releases/download/v0.5.7/ollama-linux-arm64.tgz",
            oTgz
          )
          stage = "Extracting Ollama engine..."
          TarGzExtractor.extract(oTgz, aiRootDir())
          if (ollamaBin.exists()) ollamaBin.setExecutable(true, false)
          oTgz.delete()
        }

        stage = "Checking neural human voice (edge-tts)..."
        runCatching {
          runInProot("python3 -c 'import edge_tts' 2>/dev/null || (DEBIAN_FRONTEND=noninteractive apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends python3-pip && pip3 install --break-system-packages -q edge-tts)")
        }

        stage = "Starting Ollama & F.I.R.D.A.Y AI Gateway..."
        startProcesses()
        status = "running"
        stage = "AI Server running in ${aiRootDir().absolutePath}"
        PocketNodeApp.instance.db.log("ai", "Ollama & F.I.R.D.A.Y AI Gateway started")
      } catch (t: Throwable) {
        status = "error"
        stage = "Setup error: ${t.message ?: "unknown"}"
        PocketNodeApp.instance.db.log("ai", "AI runtime error: ${t.message}")
      }
    }
  }

  private fun prepareBundledProotLibs() {
    val nativeDir = File(PocketNodeApp.instance.applicationInfo.nativeLibraryDir)
    val tallocSrc = File(nativeDir, "libtalloc.so")
    val tallocDst = File(binDir(), "libtalloc.so.2")
    if (tallocSrc.exists() && !tallocDst.exists()) {
      tallocSrc.copyTo(tallocDst, overwrite = true)
    }
  }

  fun prepareFoldersAndGatewayAssets() {
    aiRootDir(); binDir(); rootfsDir(); modelsDir(); gatewayDir(); logsDir(); tmpDir()
    val assets = PocketNodeApp.instance.assets
    val files = listOf(
      "main.py", "db.py", "keys.py", "proxy.py", "benchmark.py",
      "memory_db.py", "agents.py", "engine.py", "workflows.py", "v1_routes.py"
    )
    for (name in files) {
      assets.open("ai-gateway/$name").use { inp ->
        FileOutputStream(File(gatewayDir(), name)).use { out -> inp.copyTo(out) }
      }
    }
  }

  private fun startProcesses() {
    if (!isOllamaRunning()) {
      val ollamaLog = File(logsDir(), "ollama.log")
      val cmd = buildProotCommand(
        "export OLLAMA_MODELS=/models OLLAMA_HOST=127.0.0.1:11434 LD_LIBRARY_PATH=/ai-lib/ollama; ${runtimeConfig.toEnvExports()}; /ai-bin/ollama serve"
      )
      ollamaProc = prootProcessBuilder(cmd)
        .redirectErrorStream(true)
        .redirectOutput(ollamaLog)
        .start()
    }
    if (!isGatewayRunning()) {
      val gwLog = File(logsDir(), "gateway.log")
      val cmd = buildProotCommand(
        "cd /gateway && python3 -m uvicorn main:app --host 127.0.0.1 --port 8000"
      )
      gatewayProc = prootProcessBuilder(cmd)
        .redirectErrorStream(true)
        .redirectOutput(gwLog)
        .start()
    }
  }

  fun stopAll() {
    runCatching { gatewayProc?.destroyForcibly() }
    runCatching { ollamaProc?.destroyForcibly() }
    gatewayProc = null
    ollamaProc = null
    status = "idle"
    stage = "Stopped"
  }

  fun buildProjectProcessBuilder(projectDir: File, innerCmd: String, port: Int): ProcessBuilder? {
    val rootfs = rootfsDir()
    if (!File(rootfs, "bin/sh").exists()) return null
    val nativeDir = PocketNodeApp.instance.applicationInfo.nativeLibraryDir
    val proot = File(nativeDir, "libproot.so").absolutePath
    val portExport = if (port > 0) "PORT=$port " else ""
    val cmd = listOf(
      proot, "--link2symlink", "-0", "-r", rootfs.absolutePath,
      "-b", "/dev", "-b", "/proc", "-b", "/sys",
      "-b", "${projectDir.absolutePath}:/project",
      "-b", "${binDir().absolutePath}:/ai-bin",
      "-w", "/project",
      "/bin/sh", "-c",
      "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/ai-bin HOME=/root $portExport; $innerCmd"
    )
    return prootProcessBuilder(cmd)
  }

  private fun prootProcessBuilder(cmd: List<String>): ProcessBuilder {
    val nativeDir = PocketNodeApp.instance.applicationInfo.nativeLibraryDir
    return ProcessBuilder(cmd).apply {
      val env = environment()
      env["LD_LIBRARY_PATH"] = "${binDir().absolutePath}:$nativeDir"
      env["PROOT_LOADER"] = "$nativeDir/libproot_loader.so"
      env["PROOT_LOADER_32"] = "$nativeDir/libproot_loader32.so"
      env["PROOT_TMP_DIR"] = tmpDir().absolutePath
    }
  }

  private fun buildProotCommand(innerShellCmd: String): List<String> {
    val nativeDir = PocketNodeApp.instance.applicationInfo.nativeLibraryDir
    val proot = File(nativeDir, "libproot.so").absolutePath
    val rootfs = rootfsDir().absolutePath
    return listOf(
      proot,
      "--link2symlink",
      "-0",
      "-r", rootfs,
      "-b", "/dev",
      "-b", "/proc",
      "-b", "/sys",
      "-b", "${modelsDir().absolutePath}:/models",
      "-b", "${gatewayDir().absolutePath}:/gateway",
      "-b", "${binDir().absolutePath}:/ai-bin",
      "-b", "${File(aiRootDir(), "lib").absolutePath}:/ai-lib",
      "-w", "/gateway",
      "/bin/sh", "-c",
      "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/ai-bin HOME=/root; $innerShellCmd"
    )
  }

  private fun runInProot(innerCmd: String) {
    val proc = prootProcessBuilder(buildProotCommand(innerCmd))
      .redirectErrorStream(true)
      .start()
    val out = proc.inputStream.bufferedReader().readText()
    val code = proc.waitFor()
    if (code != 0) throw RuntimeException("proot cmd failed ($code): ${out.takeLast(200)}")
  }

  private fun execShell(cmd: String) {
    val proc = ProcessBuilder("/system/bin/sh", "-c", cmd)
      .redirectErrorStream(true)
      .start()
    val out = proc.inputStream.bufferedReader().readText()
    val code = proc.waitFor()
    if (code != 0) throw RuntimeException("shell failed ($code): ${out.takeLast(200)}")
  }

  private fun downloadFile(urlStr: String, dest: File) {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      instanceFollowRedirects = true
      connectTimeout = 20_000
      readTimeout = 180_000
    }
    if (conn.responseCode !in 200..299) {
      throw RuntimeException("HTTP ${conn.responseCode} for $urlStr")
    }
    conn.inputStream.use { inp ->
      FileOutputStream(dest).use { out -> inp.copyTo(out) }
    }
  }
}
