import type { FaceLandmarker } from '@mediapipe/tasks-vision';
import { assetUrl } from '../../../lib/utils';
import type { NormalizedPoint } from './types';

let landmarkerPromise: Promise<FaceLandmarker> | null = null;

/**
 * The face mesh model (~3.7 MB) and WASM runtime are self-hosted. They load
 * lazily, only when retouch or a face-aware effect is requested.
 */
async function getLandmarker(): Promise<FaceLandmarker> {
  if (!landmarkerPromise) {
    landmarkerPromise = (async () => {
      const { FaceLandmarker: Landmarker, FilesetResolver } = await import('@mediapipe/tasks-vision');
      const fileset = await FilesetResolver.forVisionTasks(assetUrl('mediapipe/wasm'));
      return Landmarker.createFromOptions(fileset, {
        baseOptions: {
          modelAssetPath: assetUrl('models/face_landmarker.task'),
          // CPU is deterministic across integrated GPUs and headless browsers.
          delegate: 'CPU'
        },
        runningMode: 'IMAGE',
        numFaces: 1,
        minFaceDetectionConfidence: 0.4,
        minFacePresenceConfidence: 0.4,
        minTrackingConfidence: 0.45,
        outputFaceBlendshapes: false,
        outputFacialTransformationMatrixes: false
      });
    })().catch((error) => {
      landmarkerPromise = null;
      throw error;
    });
  }
  return landmarkerPromise;
}

/**
 * Returns 478 normalised landmarks (0..1 in the original, unrotated photo) or
 * null when no portrait is found. Inference runs fully on-device.
 */
export async function detectFaceLandmarks(image: HTMLImageElement): Promise<NormalizedPoint[] | null> {
  const landmarker = await getLandmarker();
  const result = landmarker.detect(image);
  const points = result.faceLandmarks?.[0];
  if (!points || points.length < 468) return null;
  return points.map((point) => ({ x: point.x, y: point.y }));
}
