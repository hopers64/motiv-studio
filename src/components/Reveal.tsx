import { useEffect, useRef, useState, type CSSProperties, type ReactNode } from 'react';

interface RevealProps {
  children: ReactNode;
  className?: string;
  delay?: number;
  as?: 'div' | 'section' | 'li' | 'article';
}

/** Content starts visible; the hidden state is armed by JS and released once in view. */
export function Reveal({ children, className = '', delay = 0, as = 'div' }: RevealProps) {
  const ref = useRef<HTMLElement | null>(null);
  const [armed, setArmed] = useState(false);
  const [visible, setVisible] = useState(false);
  useEffect(() => {
    const element = ref.current;
    if (!element) return;
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches || !('IntersectionObserver' in window)) {
      setVisible(true);
      return;
    }
    setArmed(true);
    let secondFrame = 0;
    let cleanup: (() => void) | undefined;
    const frame = requestAnimationFrame(() => {
      secondFrame = requestAnimationFrame(() => {
        const observer = new IntersectionObserver(
          (entries) => {
            for (const entry of entries) {
              if (entry.isIntersecting) {
                setVisible(true);
                observer.disconnect();
              }
            }
          },
          { threshold: 0.01, rootMargin: '0px 0px -7% 0px' }
        );
        observer.observe(element);
        cleanup = () => observer.disconnect();
      });
    });
    return () => {
      cancelAnimationFrame(frame);
      cancelAnimationFrame(secondFrame);
      cleanup?.();
    };
  }, []);
  const Tag = as;
  return (
    <Tag
      // React's polymorphic ref type is wider than the union of intrinsic elements.
      ref={ref as never}
      className={`reveal ${armed ? 'is-armed' : ''} ${visible ? 'is-visible' : ''} ${className}`.trim()}
      style={{ '--reveal-delay': `${delay}ms` } as CSSProperties}
    >
      {children}
    </Tag>
  );
}
