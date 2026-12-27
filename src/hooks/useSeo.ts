import { useEffect } from 'react';

interface SeoInput {
  title: string;
  description: string;
  /** App-relative path beginning with "/". */
  path?: string;
  noindex?: boolean;
}

function ensureMeta(selector: string, attrs: Record<string, string>): HTMLMetaElement {
  let element = document.head.querySelector<HTMLMetaElement>(selector);
  if (!element) {
    element = document.createElement('meta');
    document.head.appendChild(element);
  }
  Object.entries(attrs).forEach(([key, value]) => element!.setAttribute(key, value));
  return element;
}

export function useSeo({ title, description, path = '/', noindex = false }: SeoInput): void {
  useEffect(() => {
    const fullTitle = title.includes('МОТИВ') ? title : `${title} — МОТИВ`;
    document.title = fullTitle;
    ensureMeta('meta[name="description"]', { name: 'description', content: description });
    ensureMeta('meta[property="og:title"]', { property: 'og:title', content: fullTitle });
    ensureMeta('meta[property="og:description"]', { property: 'og:description', content: description });
    ensureMeta('meta[name="robots"]', { name: 'robots', content: noindex ? 'noindex, nofollow' : 'index, follow' });
    ensureMeta('meta[property="og:url"]', { property: 'og:url', content: canonicalFor(path) });
    ensureMeta('meta[name="twitter:card"]', { name: 'twitter:card', content: 'summary_large_image' });
    let canonical = document.head.querySelector<HTMLLinkElement>('link[rel="canonical"]');
    if (!canonical) {
      canonical = document.createElement('link');
      canonical.rel = 'canonical';
      document.head.appendChild(canonical);
    }
    canonical.href = canonicalFor(path);
  }, [title, description, path, noindex]);
}

export function canonicalFor(path: string): string {
  const base = `${window.location.origin}${import.meta.env.BASE_URL}`;
  const relative = path.replace(/^\/+/, '');
  return new URL(relative, base.endsWith('/') ? base : `${base}/`).toString();
}
