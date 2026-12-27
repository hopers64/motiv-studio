import { useEffect, useRef, useState } from 'react';
import { useCanvasImage } from '../hooks/useCanvasImage';
import { renderPhotoToCanvas } from '../features/editor/photo/render';
import { outputAspect, type PhotoDocument } from '../features/editor/photo/types';

interface PhotoPreviewProps {
  doc: PhotoDocument;
  className?: string;
  backingWidth?: number;
  alt?: string;
}

/** Canvas-rendered preview that matches the editor and export pixel-for-pixel. */
export function PhotoPreview({ doc, className = '', backingWidth = 640, alt }: PhotoPreviewProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const { image, status } = useCanvasImage(doc.baseSrc);
  const [fontsReady, setFontsReady] = useState(false);

  useEffect(() => {
    let active = true;
    if ('fonts' in document) {
      document.fonts.ready.then(() => {
        if (active) setFontsReady(true);
      });
    } else {
      setFontsReady(true);
    }
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas || !image || status !== 'loaded') return;
    const aspect = outputAspect(doc);
    const width = Math.max(80, Math.min(backingWidth, Math.round(backingWidth)));
    const height = Math.max(1, Math.round(width / aspect));
    renderPhotoToCanvas(canvas, doc, image, { width, height });
  }, [doc, image, status, backingWidth, fontsReady]);

  const aspect = outputAspect(doc);
  const aspectLabel = doc.crop.w < 0.999 || doc.crop.h < 0.999 ? `${(doc.crop.w * (doc.rotation % 180 ? doc.naturalHeight : doc.naturalWidth)).toFixed(0)} × ${(doc.crop.h * (doc.rotation % 180 ? doc.naturalWidth : doc.naturalHeight)).toFixed(0)}` : `${doc.naturalWidth} × ${doc.naturalHeight}`;

  return (
    <canvas
      ref={canvasRef}
      className={`photo-preview ${className}`.trim()}
      style={{ aspectRatio: `${aspect}` }}
      role="img"
      aria-label={alt ?? `Превью «${doc.title}», ${aspectLabel}`}
    />
  );
}
