import React from 'react';
import {
  Folder,
  Image as ImageIcon,
  Scan,
  Wrench,
  Cloud,
} from 'lucide-react';

interface NavigationRailProps {
  currentTab: string;
  onNavigateTab: (tab: string) => void;
}

export const NavigationRail: React.FC<NavigationRailProps> = ({ currentTab, onNavigateTab }) => {
  const tabs = [
    { id: 'explorer', label: 'Explorer', icon: Folder },
    { id: 'gallery', label: 'Gallery', icon: ImageIcon },
    { id: 'scanner', label: 'Scanner', icon: Scan },
    { id: 'studio', label: 'Tools', icon: Wrench },
    { id: 'cloud', label: 'Cloud', icon: Cloud },
  ];

  return (
    <>
      {/* Mobile Bottom Navigation Bar */}
      <nav className="md:hidden fixed bottom-0 left-0 right-0 z-40 bg-slate-950/95 border-t border-slate-800/80 backdrop-blur-lg px-2 py-1.5 flex items-center justify-around safe-bottom">
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = currentTab === tab.id;
          return (
            <button
              key={tab.id}
              onClick={() => onNavigateTab(tab.id)}
              className={`flex flex-col items-center justify-center py-1 px-3 rounded-lg transition-colors min-w-[56px] ${
                isActive ? 'text-cyan-400 font-medium' : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              <Icon className="w-5 h-5 mb-0.5" />
              <span className="text-[10px] tracking-tight">{tab.label}</span>
            </button>
          );
        })}
      </nav>
    </>
  );
};
