import { Link } from 'react-router-dom';

export function BrandMark({ size = 38 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 40 40" aria-hidden="true" focusable="false">
      <rect width="40" height="40" rx="12" fill="#2f49f5" />
      <path
        d="M20 5.5c1.9 8.2 4.6 11.5 14 14.5-9.4 3-12.1 6.3-14 14.5-1.9-8.2-4.6-11.5-14-14.5 9.4-3 12.1-6.3 14-14.5Z"
        fill="#f3f4ee"
      />
      <circle cx="31.2" cy="8.8" r="3.3" fill="#ff6a3d" />
    </svg>
  );
}

interface BrandProps {
  className?: string;
  markSize?: number;
}

export function Brand({ className = '', markSize = 38 }: BrandProps) {
  return (
    <Link to="/" className={`brand ${className}`.trim()} aria-label="МОТИВ — на главную">
      <BrandMark size={markSize} />
      <span className="brand__word">
        мотив<span className="brand__dot">.</span>
      </span>
    </Link>
  );
}
