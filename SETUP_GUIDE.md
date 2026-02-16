# 🚀 Capella MCP Integration - Complete Setup Guide

> **Architecture:** Python Brain (MCP + Py4J) ↔ Java Hands (Eclipse Plugin) ↔ Capella
> **Goal:** Control Capella via Claude Desktop using natural language prompts

---

## 📋 Prerequisites Verification

### Step 1: Verify Java 17
Open PowerShell and run:
```powershell
java -version
```
**Expected output:** `openjdk version "17.0.X"`

If not Java 17, download from: https://adoptium.net/temurin/releases/?version=17

### Step 2: Verify Python
```powershell
python --version
```
**Expected output:** `Python 3.10.X` or higher

---

## 🏗️ Part A: Setting Up Eclipse RCP (The Development Environment)

### Step A1: Launch Eclipse Installer
1. Run `eclipse-inst-win64.exe` (from Eclipse RCP 2021.6 download)
2. **Select:** "Eclipse IDE for RCP and RAP Developers"
3. **Java 17 VM:** Click the folder icon and select your Java 17 installation
   - Path example: `C:\Program Files\Eclipse Adoptium\jdk-17.0.X-hotspot`
4. **Installation Folder:** Choose `C:\Eclipse-RCP-2021-06`
5. Click **Install**

### Step A2: Verify Eclipse is Using Java 17
1. Launch Eclipse
2. Go to `Help` → `About Eclipse IDE`
3. Click **Installation Details** → **Configuration** tab
4. Search for `java.version` → Should show `17.0.X`

---

## 🎯 Part B: Setting Up the Target Platform (Capella Plugins)

### Step B1: Create Target Definition File
1. In Eclipse: `File` → `New` → `Other...`
2. Search for "Target Definition" → Select it → **Next**
3. **File name:** `capella.target`
4. **Container:** Choose your project or workspace folder
5. Click **Finish**

### Step B2: Configure Target Platform
1. Double-click `capella.target` to open it
2. Click **Add...** → Select **Directory** → **Next**
3. **Location:** Browse to `C:\Users\ELMADENA\Desktop\Graduation_2_Capella_Setup\capella\plugins`
4. Click **Finish**
5. Click **Add...** again → Select **Directory** → **Next**
6. **Location:** `C:\Eclipse-RCP-2021-06\plugins` (your Eclipse installation)
7. Click **Finish**
8. **Top-right corner:** Check "Set as Active Target Platform"
9. Wait for Eclipse to resolve dependencies (this may take 2-3 minutes)
10. Click **Reload** if needed

> [!IMPORTANT]
> If you see "The specified project does not exist" when creating the target, you can leave the "Parent Folder" field **blank**. The `.target` file will be created in your workspace root.

---

## 🔧 Part C: Creating the Java Plugin (The Hands)

### Step C1: Create Plug-in Project
1. `File` → `New` → `Plug-in Project`
2. **Project name:** `org.capella.mcp.hands`
3. **Location:** `C:\Users\ELMADENA\Desktop\Graduation_repo\MCP\AE\starting_work_to_test_arch\capella-hands`
4. Click **Next**
5. **Plug-in ID:** `org.capella.mcp.hands`
6. **Plug-in Name:** `Capella MCP Hands`
7. **Execution Environment:** `JavaSE-17`
8. Check "Generate an activator"
9. **Activator:** `org.capella.mcp.hands.Activator`
10. Click **Finish**

### Step C2: Add Py4J Library
1. Create folder: Right-click project → `New` → `Folder` → Name: `lib`
2. Download Py4J: https://repo1.maven.org/maven2/net/sf/py4j/py4j/0.10.9.7/py4j-0.10.9.7.jar
3. Copy `py4j-0.10.9.7.jar` into `capella-hands/lib/`
4. **Add to Build Path:**
   - Right-click project → `Build Path` → `Configure Build Path`
   - `Libraries` tab → `Classpath` → `Add JARs...`
   - Select `org.capella.mcp.hands/lib/py4j-0.10.9.7.jar` → **OK**
5. **Add to Runtime Classpath:**
   - Open `META-INF/MANIFEST.MF`
   - Go to `Runtime` tab
   - In **Classpath** section → `Add...` → Select `lib/py4j-0.10.9.7.jar`
   - Save (Ctrl+S)

### Step C3: Import Capella Dependencies
1. Open `META-INF/MANIFEST.MF`
2. Go to `Dependencies` tab
3. In **Imported Packages**, click `Add...`:
   - `org.polarsys.capella.core.data.la` → **OK**
   - `org.eclipse.emf.ecore` → **OK**
   - `org.polarsys.capella.common.model` → **OK**

---

## 🧠 Part D: Setting Up Python Environment (The Brain)

### Step D1: Create Virtual Environment
Open PowerShell in `C:\Users\ELMADENA\Desktop\Graduation_repo\MCP\AE\starting_work_to_test_arch\python-brain`:

```powershell
python -m venv .venv
.\.venv\Scripts\Activate.ps1
```

### Step D2: Install Dependencies
```powershell
pip install py4j==0.10.9.7
pip install mcp
```

---

## 🔄 Part E: Running the System

### Step E1: Launch Capella with Plugin
1. In Eclipse, right-click `org.capella.mcp.hands` project
2. `Run As` → `Eclipse Application`
3. **New Eclipse window opens** (this is the Runtime Workbench with your plugin loaded)
4. In the **Console** of the original Eclipse, verify:
   ```
   👻 [CAPELLA HANDS] Gateway Server Started on Port 25333
   ```

### Step E2: Connect from Python
In VS Code, run the test script (created below)

### Step E3: Test with Claude Desktop
1. Configure `claude_desktop_config.json` (path in documentation)
2. Restart Claude Desktop
3. Type: "Create a logical component named Test_ECU"

---

## ⚠️ Common Pitfalls & Troubleshooting

### 1. MANIFEST.MF Errors
> [!WARNING]
> The MANIFEST.MF file is extremely sensitive to formatting.
- **End with a Blank Line:** Every `.mf` file **MUST** end with a completely empty line. If it doesn't, the last header will be ignored.
- **Singleton Directive:** If you add a `plugin.xml`, line 4 **MUST** include `;singleton:=true` (e.g., `Bundle-SymbolicName: org.capella.mcp.hands;singleton:=true`).
- **No Duplicate Headers:** Ensure `Bundle-ActivationPolicy: lazy` only appears once.

### 2. Py4J JAR Naming
> [!IMPORTANT]
> If Windows renames your download to `py4j-0.10.9.7 (1).jar`, you **MUST** rename it back to `py4j-0.10.9.7.jar`.
- The filename must match exactly in:
  - The `lib/` folder
  - `MANIFEST.MF` (Bundle-ClassPath)
  - `build.properties` (bin.includes)

### 3. Plugin Not Starting
- If the "Ghost Hand" message doesn't appear in the console:
  1. Ensure `Bundle-ActivationPolicy: lazy` is in the manifest.
  2. Check if your plugin reached the "Runtime Workbench". Go to **Help → About Eclipse → Installation Details → Plugins** and search for `org.capella.mcp.hands`. 
  3. If it's there but not starting, try adding the `plugin.xml` startup extension.

### 4. Which Console?
- **Original Eclipse:** Shows "Resolving Target" and general launch messages.
- **Runtime Workbench (New Window):** This is where your plugin's `System.out.println` messages (like the Ghost Hand logo) will appear. Always check the **Console view in the second window**.

---

## ✅ Verification Checklist

- [ ] Java 17 verified (`java -version`)
- [ ] Eclipse RCP installed and using Java 17
- [ ] Target Platform set to Capella plugins
- [ ] Py4J library added to plugin
- [ ] Python virtual environment created
- [ ] Plugin launches without errors
- [ ] Console shows "Gateway Server Started"
- [ ] Python can connect to port 25333
