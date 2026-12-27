import { useEffect, useState } from 'react';

export type ImageStatus = 'loading' | 'loaded' | 'error';

const imageCache = new Map<string, HTMLImageElement>();

/** Loads a local or data-URL image once and shares the decoded element between previews. */
export function useCanvasImage(src: string | null | undefined): {
  image: HTMLImageElement | null;
  status: ImageStatus;
} {
  const [image, setImage] = useState<HTMLImageElement | null>(() => (src ? imageCache.get(src) ?? null : null));
  const [status, setStatus] = useState<ImageStatus>(() =>
    src ? (imageCache.get(src) ? 'loaded' : 'loading') : 'error'
  );

  useEffect(() => {
    if (!src) {
      setImage(null);
      setStatus('error');
      return;
    }
    const cached = imageCache.get(src);
    if (cached) {
      setImage(cached);
      setStatus('loaded');
      return;
    }
    let cancelled = false;
    const element = new Image();
    element.decoding = 'async';
    setStatus('loading');
    element.onload = () => {
      imageCache.set(src, element);
      if (!cancelled) {
        setImage(element);
        setStatus('loaded');
      }
    };
    element.onerror = () => {
      if (!cancelled) {
        setImage(null);
        setStatus('error');
      }
    };
    element.src = src;
    return () => {
      cancelled = true;
    };
  }, [src]);

  return { image, status };
}
