import React, { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js';
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js';
import { RoomEnvironment } from 'three/examples/jsm/environments/RoomEnvironment.js';
import { Pause, Play, RotateCcw, Eye } from 'lucide-react';
import type { Exercise3DManifestEntry, GraphicsQualityMode } from '../types/entities';
import { getExerciseGlbPath, getExerciseThumbnailPath } from '../data/assetManifest';

type CameraPreset = 'THREE_QUARTER' | 'FRONT' | 'SIDE';

interface Exercise3DViewerProps {
  entry?: Exercise3DManifestEntry | null;
  exerciseName: string;
  quality: GraphicsQualityMode;
  compact?: boolean;
}

function isSoftwareGlRenderer(gl: WebGLRenderingContext | WebGL2RenderingContext): boolean {
  try {
    const ext = gl.getExtension('WEBGL_debug_renderer_info');
    if (!ext) return false;
    const renderer = String(gl.getParameter(ext.UNMASKED_RENDERER_WEBGL) || '');
    return /swiftshader|llvmpipe|software|mesa offscreen|subzero/i.test(renderer);
  } catch {
    return false;
  }
}

export const Exercise3DViewer: React.FC<Exercise3DViewerProps> = ({
  entry,
  exerciseName,
  quality,
  compact = false,
}) => {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const [playing, setPlaying] = useState(true);
  const [speed, setSpeed] = useState<0.5 | 1 | 1.5>(1);
  const [preset, setPreset] = useState<CameraPreset>(entry?.defaultCameraPreset === 'FRONT' || entry?.defaultCameraPreset === 'SIDE' ? entry.defaultCameraPreset : 'THREE_QUARTER');
  const [status, setStatus] = useState<'loading' | 'ready' | 'fallback'>('loading');
  const [force3D, setForce3D] = useState(false);

  const playingRef = useRef(playing);
  const speedRef = useRef(speed);
  const presetFnRef = useRef<((p: CameraPreset) => void) | null>(null);
  playingRef.current = playing;
  speedRef.current = speed;

  const glbPath = getExerciseGlbPath(entry);
  const thumbPath = getExerciseThumbnailPath(entry);
  const shouldAttempt3D = !!glbPath && (quality !== 'PERFORMANCE' || force3D);

  useEffect(() => {
    presetFnRef.current?.(preset);
  }, [preset]);

  useEffect(() => {
    if (!shouldAttempt3D || !glbPath) {
      setStatus('fallback');
      return;
    }
    const host = containerRef.current;
    if (!host) return;

    setStatus('loading');
    let disposed = false;
    let rafId = 0;
    let timerId: number | null = null;

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({
        antialias: quality === 'ULTRA',
        powerPreference: 'default',
        alpha: false,
      });
    } catch {
      setStatus('fallback');
      return;
    }

    const gl = renderer.getContext();
    const isSoftware = isSoftwareGlRenderer(gl);
    const maxDpr = isSoftware ? 1 : quality === 'ULTRA' ? Math.min(window.devicePixelRatio || 1, 2) : Math.min(window.devicePixelRatio || 1, 1.5);
    renderer.setPixelRatio(maxDpr);
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.1;
    renderer.shadowMap.enabled = !isSoftware && quality === 'ULTRA';
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;

    const scene = new THREE.Scene();
    scene.background = new THREE.Color('#0E1118');

    const pmrem = new THREE.PMREMGenerator(renderer);
    const envTex = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;
    scene.environment = envTex;

    const width = host.clientWidth || 320;
    const height = host.clientHeight || 280;
    renderer.setSize(width, height);
    host.innerHTML = '';
    host.appendChild(renderer.domElement);
    renderer.domElement.style.display = 'block';
    renderer.domElement.style.width = '100%';
    renderer.domElement.style.height = '100%';

    const camera = new THREE.PerspectiveCamera(36, width / height, 0.05, 50);
    camera.position.set(2.2, 1.7, 2.8);

    const controls = new OrbitControls(camera, renderer.domElement);
    controls.enableDamping = true;
    controls.dampingFactor = 0.08;
    controls.enablePan = false;
    controls.minDistance = 1.2;
    controls.maxDistance = 6.5;
    controls.maxPolarAngle = Math.PI * 0.49;

    // 3-point warm/cool studio lighting
    const hemi = new THREE.HemisphereLight('#DCE8FF', '#221E18', 0.65);
    scene.add(hemi);
    const keyLight = new THREE.DirectionalLight('#FFF3DC', 2.2);
    keyLight.position.set(3.2, 4.5, 3.0);
    if (renderer.shadowMap.enabled) {
      keyLight.castShadow = true;
      keyLight.shadow.mapSize.set(1024, 1024);
      keyLight.shadow.bias = -0.0004;
    }
    scene.add(keyLight);
    const rimLight = new THREE.DirectionalLight('#60A5FA', 0.9);
    rimLight.position.set(-3.0, 2.6, -2.8);
    scene.add(rimLight);

    // Subtle grounded floor disc
    const floorGeo = new THREE.CircleGeometry(2.6, 48);
    const floorMat = new THREE.MeshStandardMaterial({
      color: '#141822',
      roughness: 0.9,
      metalness: 0.1,
    });
    const floor = new THREE.Mesh(floorGeo, floorMat);
    floor.rotation.x = -Math.PI / 2;
    floor.position.y = 0;
    floor.receiveShadow = true;
    scene.add(floor);

    const ringGeo = new THREE.RingGeometry(1.15, 1.18, 64);
    const ringMat = new THREE.MeshBasicMaterial({ color: '#D4AF37', transparent: true, opacity: 0.22, side: THREE.DoubleSide });
    const ring = new THREE.Mesh(ringGeo, ringMat);
    ring.rotation.x = -Math.PI / 2;
    ring.position.y = 0.004;
    scene.add(ring);

    let mixer: THREE.AnimationMixer | null = null;
    let modelRoot: THREE.Object3D | null = null;
    let targetCenter = new THREE.Vector3(0, 0.9, 0);
    let camDist = 3.0;

    const applyPreset = (p: CameraPreset) => {
      const y = targetCenter.y;
      if (p === 'FRONT') camera.position.set(0, y + 0.15, camDist);
      else if (p === 'SIDE') camera.position.set(camDist, y + 0.15, 0);
      else camera.position.set(camDist * 0.68, y + camDist * 0.34, camDist * 0.72);
      controls.target.copy(targetCenter);
      controls.update();
    };
    presetFnRef.current = applyPreset;

    const loader = new GLTFLoader();
    loader.load(
      glbPath,
      (gltf) => {
        if (disposed) return;
        const root = gltf.scene;
        modelRoot = root;

        root.traverse((obj) => {
          if (obj instanceof THREE.Mesh) {
            obj.castShadow = renderer.shadowMap.enabled;
            obj.receiveShadow = renderer.shadowMap.enabled;
          }
        });

        // Normalize scale & center cleanly on ground plane y=0
        const box = new THREE.Box3().setFromObject(root);
        const size = new THREE.Vector3();
        box.getSize(size);
        const maxDim = Math.max(size.x, size.y, size.z, 0.01);
        const scale = 1.65 / maxDim;
        root.scale.setScalar(scale);

        const scaledBox = new THREE.Box3().setFromObject(root);
        const scaledCenter = new THREE.Vector3();
        scaledBox.getCenter(scaledCenter);
        root.position.x -= scaledCenter.x;
        root.position.z -= scaledCenter.z;
        root.position.y -= scaledBox.min.y;

        scene.add(root);

        const finalBox = new THREE.Box3().setFromObject(root);
        const finalSize = new THREE.Vector3();
        finalBox.getCenter(targetCenter);
        finalBox.getSize(finalSize);
        const radius = Math.max(finalSize.x, finalSize.y, finalSize.z) * 0.55;
        const fovRad = THREE.MathUtils.degToRad(camera.fov);
        camDist = Math.max(1.9, (radius / Math.sin(fovRad / 2)) * 1.15);
        applyPreset(preset);

        if (gltf.animations && gltf.animations.length > 0) {
          mixer = new THREE.AnimationMixer(root);
          const preferred = entry?.clipName
            ? gltf.animations.find((a) => a.name === entry.clipName) ?? gltf.animations[0]
            : gltf.animations[0];
          const action = mixer.clipAction(preferred);
          action.play();
        }
        setStatus('ready');
      },
      undefined,
      () => {
        if (!disposed) setStatus('fallback');
      }
    );

    const clock = new THREE.Clock();
    const renderFrame = () => {
      if (disposed) return;
      const dt = Math.min(clock.getDelta(), 0.05);
      if (mixer && playingRef.current) {
        mixer.update(dt * speedRef.current);
      }
      controls.update();
      renderer.render(scene, camera);

      if (isSoftware) {
        timerId = window.setTimeout(() => {
          if (!disposed) rafId = window.requestAnimationFrame(renderFrame);
        }, 65);
      } else {
        rafId = window.requestAnimationFrame(renderFrame);
      }
    };
    rafId = window.requestAnimationFrame(renderFrame);

    const ro = new ResizeObserver((entries) => {
      if (disposed) return;
      for (const e of entries) {
        const w = Math.max(120, Math.floor(e.contentRect.width));
        const h = Math.max(120, Math.floor(e.contentRect.height));
        camera.aspect = w / h;
        camera.updateProjectionMatrix();
        renderer.setSize(w, h);
      }
    });
    ro.observe(host);

    return () => {
      disposed = true;
      presetFnRef.current = null;
      window.cancelAnimationFrame(rafId);
      if (timerId !== null) window.clearTimeout(timerId);
      ro.disconnect();
      controls.dispose();
      mixer?.stopAllAction();
      if (modelRoot) {
        modelRoot.traverse((obj) => {
          if (obj instanceof THREE.Mesh) {
            obj.geometry?.dispose();
            const mats = Array.isArray(obj.material) ? obj.material : [obj.material];
            for (const mat of mats) mat?.dispose();
          }
        });
      }
      floorGeo.dispose();
      floorMat.dispose();
      ringGeo.dispose();
      ringMat.dispose();
      envTex.dispose();
      pmrem.dispose();
      renderer.dispose();
    };
  }, [shouldAttempt3D, glbPath, quality, entry?.clipName]);

  if (!shouldAttempt3D || status === 'fallback') {
    return (
      <div className="rounded-2xl overflow-hidden border border-[var(--border)] bg-[#0E1118]">
        <div className={`relative w-full flex items-center justify-center ${compact ? 'h-48' : 'h-72'}`}>
          {thumbPath ? (
            <img
              src={thumbPath}
              alt={`${exerciseName} demonstration`}
              className="h-full w-full object-contain bg-[#0E1118]"
            />
          ) : (
            <div className="px-6 text-center text-sm text-[var(--text-secondary)]">
              Guide-only exercise — review technique cues and safety notes below.
            </div>
          )}
        </div>
        {glbPath && quality === 'PERFORMANCE' && (
          <div className="border-t border-[var(--border)] bg-[var(--surface)] px-3 py-2 flex items-center justify-between">
            <span className="text-xs text-[var(--text-secondary)]">Performance mode active (thumbnail preview)</span>
            <button
              type="button"
              onClick={() => setForce3D(true)}
              className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--accent)] hover:underline whitespace-nowrap shrink-0"
            >
              <Eye className="w-3.5 h-3.5" /> Load 3D
            </button>
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="rounded-2xl overflow-hidden border border-[var(--border)] bg-[#0E1118]">
      <div className={`relative w-full ${compact ? 'h-56' : 'h-80'}`}>
        <div ref={containerRef} className="w-full h-full" />
        {status === 'loading' && (
          <div className="absolute inset-0 flex flex-col items-center justify-center bg-[#0E1118]/90 text-xs text-[var(--text-secondary)] gap-2 pointer-events-none">
            {thumbPath && (
              <img src={thumbPath} alt="" className="w-24 h-24 object-contain opacity-60 rounded-lg" />
            )}
            <span>Loading interactive 3D form model…</span>
          </div>
        )}
      </div>
      {/* Solid control dock below WebGL canvas (no backdrop-blur over WebGL) */}
      <div className="border-t border-[var(--border)] bg-[var(--surface)] px-3 py-2 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => setPlaying((p) => !p)}
            aria-label={playing ? 'Pause animation' : 'Play animation'}
            className="h-8 px-2.5 rounded-lg border border-[var(--border)] bg-[var(--surface-elevated)] text-[var(--text-primary)] inline-flex items-center gap-1.5 text-xs font-medium hover:border-[var(--accent)]"
          >
            {playing ? <Pause className="w-3.5 h-3.5" /> : <Play className="w-3.5 h-3.5" />}
            {playing ? 'Pause' : 'Play'}
          </button>
          {([0.5, 1, 1.5] as const).map((s) => (
            <button
              key={s}
              type="button"
              onClick={() => setSpeed(s)}
              className={`h-8 px-2 rounded-lg text-xs font-mono-num border ${
                speed === s
                  ? 'border-[var(--accent)] bg-[var(--accent-container)] text-[var(--accent)]'
                  : 'border-[var(--border)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
              }`}
            >
              {s}×
            </button>
          ))}
        </div>
        <div className="flex items-center gap-1.5">
          {([
            ['THREE_QUARTER', '3/4'],
            ['FRONT', 'Front'],
            ['SIDE', 'Side'],
          ] as [CameraPreset, string][]).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setPreset(key)}
              className={`h-8 px-2 rounded-lg text-xs border whitespace-nowrap shrink-0 ${
                preset === key
                  ? 'border-[var(--accent)] bg-[var(--accent-container)] text-[var(--accent)]'
                  : 'border-[var(--border)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
              }`}
            >
              {label}
            </button>
          ))}
          <button
            type="button"
            onClick={() => presetFnRef.current?.(preset)}
            aria-label="Reset camera"
            className="h-8 w-8 rounded-lg border border-[var(--border)] text-[var(--text-secondary)] hover:text-[var(--text-primary)] inline-flex items-center justify-center"
          >
            <RotateCcw className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>
    </div>
  );
};
