import { useCallback, useMemo, useReducer } from 'react';

interface HistoryState<T> {
  past: T[];
  present: T;
  future: T[];
  lastKey?: string;
  lastAt: number;
}

type HistoryAction<T> =
  | { type: 'set'; updater: (current: T) => T; coalesce?: string; at: number }
  | { type: 'undo' }
  | { type: 'redo' }
  | { type: 'reset'; value: T }
  | { type: 'seal' };

function reducer<T>(state: HistoryState<T>, action: HistoryAction<T>): HistoryState<T> {
  switch (action.type) {
    case 'set': {
      const next = action.updater(state.present);
      if (next === state.present) return state;
      if (JSON.stringify(next) === JSON.stringify(state.present)) return state;
      const shouldCoalesce =
        Boolean(action.coalesce) &&
        state.lastKey === action.coalesce &&
        action.at - state.lastAt < 900;
      return {
        past: shouldCoalesce ? state.past : [...state.past.slice(-59), state.present],
        present: next,
        future: [],
        lastKey: action.coalesce,
        lastAt: action.at
      };
    }
    case 'undo': {
      if (!state.past.length) return state;
      const previous = state.past[state.past.length - 1];
      return {
        past: state.past.slice(0, -1),
        present: previous,
        future: [state.present, ...state.future],
        lastKey: undefined,
        lastAt: 0
      };
    }
    case 'redo': {
      if (!state.future.length) return state;
      const [next, ...rest] = state.future;
      return {
        past: [...state.past, state.present],
        present: next,
        future: rest,
        lastKey: undefined,
        lastAt: 0
      };
    }
    case 'reset':
      return { past: [], present: action.value, future: [], lastKey: undefined, lastAt: 0 };
    case 'seal':
      return state.lastKey ? { ...state, lastKey: undefined } : state;
    default:
      return state;
  }
}

export function useHistory<T>(initial: T | (() => T)) {
  const initialValue = useMemo(() => (typeof initial === 'function' ? (initial as () => T)() : initial), []);
  const [state, dispatch] = useReducer(reducer<T>, {
    past: [],
    present: initialValue,
    future: [],
    lastAt: 0
  } as HistoryState<T>);

  const set = useCallback((updater: (current: T) => T, coalesce?: string) => {
    dispatch({ type: 'set', updater, coalesce, at: Date.now() });
  }, []);
  const undo = useCallback(() => dispatch({ type: 'undo' }), []);
  const redo = useCallback(() => dispatch({ type: 'redo' }), []);
  const reset = useCallback((value: T) => dispatch({ type: 'reset', value }), []);
  const seal = useCallback(() => dispatch({ type: 'seal' }), []);

  return {
    present: state.present,
    set,
    undo,
    redo,
    reset,
    seal,
    canUndo: state.past.length > 0,
    canRedo: state.future.length > 0
  };
}
