# PROJECT BEAST MODE — ASCENSION 4.0
## Phase 7.1C (Stage C2) — Refined Hybrid Concept Approval & Track 1 Production Audit

**Stage:** `Stage C2 — Refined Hybrid Concept Approval` (Strict Stop Gate — **No 3D model or APK modified; `v2.4.2-beta` preserved byte-for-byte untouched**)  
**Date:** 2026-12-15  
**Selected Direction:** **60% Concept A (Obsidian Spartan) + 25% Concept C (Divine Guardian) + 15% Concept B (Bronze Titan Warrior)**  
**Helmet Policy:** **Helmet ON by default** + **1-tap Helmet On/Off toggle** (with high-craft exposed face)  
**Target Rank:** **Rank 3 — Warrior** (disciplined mid-tier evolution; divine crowns, celestial capes, elaborate filigree, runes, and supernatural auras strictly reserved for Ranks 4–10)

---

## 1. Stage C2 Refined Hybrid Concept Boards (Pending Visual Sign-Off)

| Deliverable | File Path | Contents |
|---|---|---|
| **Refined Hybrid 4-View Turnaround** | `docs/concepts/phase_7_1c/stage_c2/stage_c2_hybrid_warrior_turnaround_board.png` | Full-body **Front**, **Three-Quarter**, **Side**, and **Rear** views (Helmet ON default, broad athletic V-taper, sculpted matte-obsidian & antique-bronze muscle cuirass, rear cross-harness backplate, layered pteruges, contoured greaves, laced boots, locked PBR palette & Rank 3 scope guardrail) |
| **Refined Hybrid Details & Sanctuary Board** | `docs/concepts/phase_7_1c/stage_c2/stage_c2_hybrid_warrior_details_board.png` | (1) **Helmet ON** Corinthian macro close-up, (2) **Helmet OFF** high-craft exposed face close-up, (3) **Armour, Olympian Engravings & Fingerless Gauntlet** macro close-up, (4) **Ascension Sanctuary** obsidian pillars, carved octagonal pedestal & warm directional/rim lighting |

> *Disclosure: Both boards are 2D artistic production references for locking final visual direction before Stage C3 3D sculpting. They are not 3D renders.*

---

## 2. How This Design Preserves the 10-Rank Visual Evolution System

- **Ranks 1–2 (Initiate / Recruit):** Athletic base body, dark charcoal training wraps, stitched leather bracers/belt (exposed face).
- **Rank 3 (Warrior — THIS VERTICAL SLICE):** Matte obsidian & antique bronze Corinthian helmet (1-tap toggle ON/OFF), sculpted muscle cuirass with subtle triple-chevron + restrained temple laurel engraving, beveled multi-tier pauldrons, buckled leather belt with layered pteruges, engraved fingerless gauntlets, contoured greaves & dark leather combat boots. **Intentionally excludes capes, crowns, ornate gold filigree, glowing god-eyes, and auras.**
- **Ranks 4–6 (Spartan → Titan → Olympian):** Progressive addition of crimson/obsidian draped battle cloak, richer bronze-to-gold relief inlays, elaborated shoulder crests, and engraved leg/arm filigree.
- **Ranks 7–10 (Ascendant → Demigod → Greek God → Living Legacy):** Divine laurel/sovereign crowns, celestial marble/platinum/obsidian armour tiers, luminous emissive rune seams, and radiant Ascension halos.

---

## 3. Live Track 1 Feasibility & Licensing Audit (Container Hardware + Free/Open 3D Tools)

Per Section 3, we empirically audited the build container and live open-source Image-to-3D / external asset ecosystems before writing a single line of Stage C3 modelling code:

### Container Environment (Verified)
- **Compute:** 4 vCPU, 12 GiB RAM (`4.3 GiB` free), **No local CUDA/GPU (`NO_GPU_CUDA`)**, `375 GiB` disk, **Blender 4.2.9 LTS** (headless Cycles + glTF 2.0 exporter), `ffmpeg` (available for Stage C4 turntable & animation `.mp4`/`.gif` previews).

### Live Open-Weight / Free AI-Assisted 3D Sculpt Providers Audit
| Tool / Provider | Live Availability (Verified 2026-12-15) | License | MIT Open-Source Repo Redistribution Safe? | Technical Assessment for Stage C3 |
|---|---|---|---|---|
| **TencentARC `InstantMesh`** (`tencentarc-instantmesh.hf.space`) | **`RUNNING`** (`zero-a10g` free ZeroGPU) | **Apache 2.0** (code + weights) | **YES** (with standard Apache 2.0 attribution) | **Viable Track 1 Modular Sculpt Generator** — best used for isolated hard-surface hero armour components (Corinthian Helmet, Muscle Cuirass shell, Carved Pedestal) generated from cropped concept views, then symmetrized, quad-retopologized, UV-unwrapped & normal/AO-baked in Blender 4.2 LTS. |
| **Stability AI `TripoSR`** (`stabilityai/TripoSR`) | Public HF Space currently `RUNTIME_ERROR`; weights hosted on HF | **MIT License** (code + weights) | **YES** (unrestricted MIT) | Weights can run locally on CPU as a backup if ZeroGPU quota throttles, though geometric sharpness is lower than InstantMesh/hand sculpting. |
| **Stability AI `Stable Fast 3D (SF3D)`** (`stabilityai-stable-fast-3d.hf.space`) | **`RUNNING`** (`zero-a10g`) | **Stability AI Community License** | **CAUTION / NOT PURE MIT** (revenue cap & non-OSI community terms — avoid for MIT repo redistribution unless explicitly approved) | Excluded by default to protect open-source MIT redistribution cleanliness. |
| **Tencent `Hunyuan3D-2`** (`tencent-hunyuan3d-2.hf.space`) | **`RUNNING`** (`zero-a10g`) | **Tencent Hunyuan Community License** | **NO** (explicitly excludes EU, UK, and South Korea + MAU caps) | **Rejected** for open-source redistribution compliance. |
| **Microsoft `TRELLIS`** (`microsoft-trellis.hf.space`) | Public HF Space `CONFIG_ERROR`; mixed downstream helper licenses | MIT core / mixed components | **CONDITIONAL** | Unavailable on public Space & requires component license scrub. |
| **Paid Commercial 3D Generators / Marketplaces** (Meshy, Tripo3D, Rodin, Sketchfab Store, freelance ZBrush artist) | External | Commercial | Depends on purchase license | **Not introduced** (requires explicit user approval & budget). |

### Honest Track 1 Risk & Quality Boundary Disclosure
1. **What AI Image-to-3D (`InstantMesh` Apache 2.0) CAN & CANNOT Do Alone:** Single-image 3D models produce fused, static statue meshes with blurry faces/fingers and baked shading — **never** a usable full-body rigged character directly.
2. **Recommended Stage C3 Hybrid Track 1 Architecture (Zero Paid Services):**
   - **Step 1 (Modular AI-Assisted Sculpting + Blender Refinement):** Generate isolated high-relief sculptural forms (**Corinthian Helmet**, **Muscle Cuirass**, **Octagonal Carved Sanctuary Pedestal**) via Apache 2.0 `InstantMesh` (or MIT `TripoSR` if ZeroGPU throttles), then **symmetrize, clean, thicken, bevel-sharpen, quad-retopologize, UV-unwrap, and bake high-to-low Tangent-Space Normal + Ambient Occlusion + Curvature maps** in **Blender 4.2.9 LTS** using clean CC0 Poly Haven PBR materials (stripping baked lighting from AI diffuse maps).
   - **Step 2 (Heroic Organic Anatomy, Exposed Face & 53-Bone Rig):** Sculpt & morph the CC0 MakeHuman `hm08` anatomical base into the **broad-shouldered V-taper athletic silhouette** with **sculpted facial brow/jaw expression**, articulated 5-finger hands, realistic eyes, and a clean **1-tap `equip_helmet` modular bone-parented toggle** (Helmet ON by default; Helmet OFF reveals the finished exposed face cleanly).
   - **Step 3 (Early Blocker Stop-Gate):** Before rigging or building any APK, we will inspect the Cycles close-ups of the sculpted Corinthian Helmet + Cuirass + Exposed Face. **If free ZeroGPU quotas or InstantMesh sculpt resolution cannot genuinely achieve the approved Stage C2 art quality, we will stop immediately and report the exact blocker rather than shipping another generic mannequin.**

---

## 4. Stage C2 Sign-Off Required Before Starting Stage C3

Please review the two Stage C2 boards (`stage_c2_hybrid_warrior_turnaround_board.png` and `stage_c2_hybrid_warrior_details_board.png`) and confirm:
1. **Visual Approval:** Do you approve this refined hybrid Level 3 Warrior (4-view turnaround, Corinthian Helmet ON, Exposed Face OFF, Armour/Gauntlet macro, and Ascension Sanctuary pedestal/lighting) to lock as the official Stage C3 sculpting blueprint — or would you like any concept tweaks first?
2. **Track 1 Execution Authorization:** Do you approve running the **free Apache 2.0 `InstantMesh` + Blender 4.2 LTS modular retopo/bake/rig pipeline** (with strict early quality stop-gate if free AI sculpt fidelity falls short), or do you plan to supply an externally sculpted `.blend`/`.glb`?
