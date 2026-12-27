import { addCollection, Icon as IconifyIcon } from '@iconify/react';
import solarIcons from './solar-subset.json';
import type { CSSProperties } from 'react';

// Only the used Solar icons are registered locally: icons never depend on a runtime API call.
addCollection(solarIcons as Parameters<typeof addCollection>[0]);

interface IconProps {
  name: string;
  size?: number | string;
  className?: string;
  style?: CSSProperties;
  label?: string;
}

export function Icon({ name, size = 20, className, style, label }: IconProps) {
  return (
    <IconifyIcon
      icon={`solar:${name}`}
      width={size}
      height={size}
      className={className}
      style={style}
      aria-hidden={label ? undefined : true}
      aria-label={label}
      role={label ? 'img' : undefined}
    />
  );
}
