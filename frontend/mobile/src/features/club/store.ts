import { create } from 'zustand';
import type { ClubFilter } from './types';

type ClubUiState = {
  activeTab: 'suggestions' | 'mine';
  filter: Partial<ClubFilter>;
  setTab: (tab: ClubUiState['activeTab']) => void;
  setFilter: (filter: Partial<ClubFilter>) => void;
};
const DEFAULT_FILTER: Partial<ClubFilter> = { sortBy: 'memberCount', direction: 'desc' };
export const useClubUiStore = create<ClubUiState>((set) => ({
  activeTab: 'suggestions',
  filter: DEFAULT_FILTER,
  setTab: (activeTab) => set({ activeTab }),
  setFilter: (filter) => set({ filter }),
}));
