# Muscle & Skeleton Visualization Specification (Phase 5.8H)

**Renderer:** Google Filament `1.56.0` (`UbershaderProvider` + `MaterialInstance` parameter overrides)  
**Compatibility Target:** Preserves existing `MuscleHighlightMode` (`PRIMARY_AND_SECONDARY`, `PRIMARY_ONLY`, `OFF`) while upgrading from flat capsules to multi-layer anatomical visualization.

---

## 1. Four Interactive Visualization Modes

| Mode ID | User-Facing Label | Visual Representation | Clinical / Training Purpose |
|---|---|---|---|
| `SURFACE_ANATOMY` | **Natural** | Clean neutral-athletic human form with subtle surface skin/muscle contour shading, warm-neutral studio lighting, zero glowing overlays. | Uncluttered form & posture check (spine neutral curve, knee tracking, bar path). |
| `SURFACE_HIGHLIGHT` | **All Muscles / Primary Only** | Contoured human mesh with targeted **Filament PBR + subtle emissive highlight** over primary target muscles (Electric Lime `#A3E635` / Spartan Gold `#D4AF37`) and secondary synergists (System Blue `#38BDF8` soft tint). | Connects exercise form directly to the biomechanically loaded muscle groups (`Train` screen muscle pills). |
| `ECORCHE_MUSCLE` | **Muscle Anatomy (Ecorché)** | Swaps base skin albedo/normal layers (via Filament layer mask or `MaterialInstance` texture/factor swap) to a sculpted crimson striated **ecorché muscle fiber map** (`Pectoralis Major`, `Latissimus Dorsi`, `Rectus Abdominis`, `Deltoid Heads`, `Quadriceps`, `Hamstrings`, `Gluteus Maximus`, `Erector Spinae`, `Gastrocnemius`), brightening engaged groups dynamically. | High-clarity visual education of muscle fiber alignment and synergistic recruitment. |
| `BIOMECHANICAL_SKELETON` | **Skeleton & Joint Axis** | Renders the articulated **rigid anatomical skeleton layer** (cranium, cervical/thoracic/lumbar vertebral column, ribcage, pelvis, scapulae, humeri, radius/ulna, femurs, tibiae, feet) beneath a `15%–22%` translucent skin ghost silhouette, with joint-pivot rings on active prime-mover articulations (hip hinge, knee flexion, glenohumeral abduction). | Teaches neutral spine alignment, scapular retraction, bar path mechanics, and knee-over-toe tracking without ambiguity. |

---

## 2. Rendering Mechanics in Google Filament 1.56.0

Because `FilamentExerciseViewport` uses `gltfio`'s `UbershaderProvider` (without requiring custom compiled `.filamat` shaders unless needed), all four modes execute cleanly with existing Filament `1.56.0` APIs:

1. **Multi-Material Sub-Primitives (`mat_muscle_<region>`):**
   - Split the single continuous human skin/muscle UV mesh at the `index` buffer level by anatomical muscle region (`16` named materials sharing **one unified tangent-space normal/AO texture**, eliminating visible seams at borders!).
   - Toggling `SURFACE_HIGHLIGHT` vs `SURFACE_ANATOMY` takes `< 0.1 ms` via `MaterialInstance.setParameter("baseColorFactor", ...)` and `setParameter("emissiveFactor", ...)` — zero GLB reload.
2. **Skeleton Overlay via `RenderableManager.setLayerMask`:**
   - The `26` rigid bone meshes sit parented directly to the `42`-joint glTF `skin` hierarchy inside the same asset (`skel_spine_lumbar`, `skel_pelvis`, `skel_femur_l/r`, etc.).
   - When `BIOMECHANICAL_SKELETON` is off, `RenderableManager.setLayerMask(boneInst, 0xFF, 0x00)` skips drawing bones at zero cost.
   - When enabled, `RenderableManager.setLayerMask(boneInst, 0xFF, 0x01)` renders crisp ivory-bone geometry while `mat_skin_base` switches to alpha-blended translucent silhouette (`alphaMode = BLEND` / low opacity factor) or recessed dark wire-contour material.
3. **Ecorché Texture Binding (`MaterialInstance` Parameter):**
   - Either bundle the striated ecorché mesh primitive on layer bit `0x02` (instant bitmask flip between skin `0x01` and ecorché `0x02`) OR bind a dedicated material slot with shared skeleton skinning matrices so `100%` of skeletal deformations align down to the millimeter.
   - **Preferred Method:** **Dual Skinning-Linked Submesh Layer (`0x01` Skin vs `0x02` Ecorché vs `0x04` Skeleton Bones)**. Both skin and ecorché share the exact same glTF `skin` joint indices (`+0` extra animation data), switching cleanly via `view.setVisibleLayers(...)` / `RenderableManager.setLayerMask(...)` in `1` frame!

---

## 3. UI Integration Contract (Preserving `Exercise3DModels.kt`)

- Existing `MuscleHighlightMode` (`PRIMARY_AND_SECONDARY`, `PRIMARY_ONLY`, `OFF`) extends cleanly into an orthogonal **`AnatomicalViewMode`** selector (`NATURAL`, `MUSCLE_HIGHLIGHT`, `ECORCHE`, `SKELETON`) once the Blender vertical-slice anatomical GLBs pass visual acceptance.
- All `8` canonical camera presets (`THREE_QUARTER`, `FRONT`, `SIDE`, `REAR`, `TOP`, etc.) + `PlaybackSpeed` (`0.5x`, `1.0x`, `1.5x`) + phase scrubs remain unaffected.
