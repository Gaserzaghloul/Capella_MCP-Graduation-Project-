# MODERN CAPELLA STANDARDS (SOURCE OF TRUTH)

> [!IMPORTANT]
> **AGENT DISCOVERY RULE**: Before your first action, you MUST call `get_modeling_standards`. This ensures you follow the Arcadia methodology, MCP safety limits, and the Semantic-Visual synchronization rules.

## 1. Core Methodology: ARCADIA
- **Layer Isolation**: Follow the strict hierarchy: System Analysis (SA) ➔ Logical Architecture (LA) ➔ Physical Architecture (PA).
  - DO NOT skip layers.
  - DO NOT create Physical Components before their Logical realizations exist.
- **Topological Ordering**: 
  - 1. Create Actors/Components ➔ 2. Create Functions ➔ 3. Allocate Functions ➔ 4. Create Exchanges ➔ 5. Sync Diagrams.
- **Validation**: Call `validate_model` after completing each architectural layer.

## 2. The Semantic-Visual Split (CRITICAL)
- **Database vs. Drawing**: Creating an element in the model does NOT automatically draw it on the screen.
- **Universal Smart Sync**: After any semantic change, you MUST call `refresh_diagram`. 
  - **Logic**: Our `refresh_diagram` tool is intelligent. It will detect the diagram type (SAB/LAB/PAB) and incrementally add missing elements without creating duplicates or destroying manual layouts.
  - **Never Hallucinate**: Do not tell the user an element is "visible" until you have successfully called `refresh_diagram`.

## 3. MCP Operational Invariants
- **Connectivity**: ALWAYS call `ping` as your very first tool call to verify the Java bridge is alive.
- **State Awareness**: NEVER assume the model state. ALWAYS call `get_model_elements` before starting a new task or if you encounter an error.
- **Mandatory Continuity**: If you are editing an existing project or continuing a previous session, you MUST call `get_model_elements` immediately. This is the only way to synchronize your internal state with the actual model contents and prevent duplicate elements.
- **Idempotency**: Before creating an element, check the `get_model_elements` JSON. If an element with that name already exists, REUSE it; do not attempt to create a duplicate.
- **Tool Limits**: Maintain a maximum of 100 tool calls per session. If you hit an error during diagram population, call `refresh_diagram` once before retrying.

## 4. General Safety & Hygiene
- **Batching**: Use `begin_batch` and `end_batch` only for complex multi-step operations to improve performance.
- **No Placeholders**: Do not use "Temp" or "Placeholder" names. Use professional engineering terminology.
- **Diagram Names**: Respect existing diagram names found in the model elements. Do not create "New LAB 1" if "Heating LAB" already exists.

## 5. Layer-Specific Tool Sequencing

### System Analysis (SA)
1. **Model**: `create_system_actor` ➔ `create_system_function`
2. **Logic**: `allocate_system_function` ➔ `create_functional_exchange`
3. **Visual**: `create_sab_diagram` (Initial) ➔ `refresh_diagram` (Updates)

### Logical Architecture (LA)
1. **Transition**: `transition_entire_layer(SA_TO_LA)` ➔ `list_logical_functions`
2. **Model**: `create_logical_component` ➔ `allocate_logical_function`
3. **Logic**: `create_component_exchange` ➔ `allocate_functional_exchange`
4. **Visual**: `create_lab_diagram` (Initial) ➔ `refresh_diagram` (Updates)

### Physical Architecture (PA)
1. **Transition**: `transition_entire_layer(LA_TO_PA)` ➔ `list_physical_components`
2. **Hardware**: `create_node_pc` (Physical Nodes) ➔ `create_physical_link` (Hardware links)
3. **Software**: `deploy_behavior_pc` (Mapping SW to HW) ➔ `allocate_physical_function`
4. **Visual**: `create_pab_diagram` (Initial) ➔ `refresh_diagram` (Updates)

## 6. Diagram Management Logic
- **Creation vs. Update**: 
  - If a diagram (SAB/LAB/PAB) does NOT exist in the model: Use the specific `create_*_diagram` tool to instantiate it.
  - If a diagram ALREADY exists: ALWAYS use `refresh_diagram`. Our intelligent backend will automatically perform a "Smart Sync" to add any new components to that specific canvas.
- **Naming Protocol**: Never append "1", "2", or "New" to diagram names. Use the project's standard names (e.g., "Heating LAB") to ensure the `refresh_diagram` tool can find and update the correct canvas.
- **Visual Integrity**: The `refresh_diagram` tool is non-destructive. It will incrementally add new components to the diagram while preserving any manual positioning or layout work you have already performed.

## 7. Security-Scoped Model Cleanup

> [!CAUTION]
> The LLM is granted LIMITED cleanup capability. The Java backend enforces all security rules — the LLM cannot override them.

### Decision Tree (ALWAYS follow this order):
1. **Uncertain?** → Use `mark_as_deprecated`. It is always safe.
2. **Confirmed orphan (zero connections)?** → Use `delete_orphaned_element`.
3. **Has any connections?** → The backend will BLOCK the delete. Remove connections first or use `mark_as_deprecated`.

### Rules:
- **Prefer Soft Delete**: Always prefer `mark_as_deprecated` over `delete_orphaned_element` when in doubt. It is non-destructive and reversible.
- **Scan Before Cleanup**: ALWAYS call `get_model_elements` first to identify the exact name of the element to clean up. Never guess element names.
- **Orphan Verification**: Before calling `delete_orphaned_element`, visually confirm in `get_model_elements` that the element has no exchanges, allocations, or realizations.
- **Never Bulk Delete**: Do NOT call cleanup tools in a loop to mass-delete elements. Delete one element at a time and verify after each deletion.
- **Deprecated Folder**: Elements moved to the "Deprecated" folder by `mark_as_deprecated` are visible in the Capella Project Explorer. A human engineer must review and permanently delete them.



