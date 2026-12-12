import { NativeModules, NativeEventEmitter } from 'react-native';

export type Platform = 'youtube' | 'facebook' | 'tiktok' | 'x' | 'custom';
export type Destination = { id: string; platform: Platform; url: string; keyMasked: string; enabled: boolean };
export type Preset = 'low' | 'balanced' | 'high';

const N = NativeModules.StreamEngine;
export const events = new NativeEventEmitter(N);

export const StreamEngine = {
  addDestination: (p: Platform, url: string, key: string): Promise<string> => N.addDestination(p, url, key),
  removeDestination: (id: string): Promise<boolean> => N.removeDestination(id),
  listDestinations: (): Promise<Destination[]> => N.listDestinations(),
  requestStart: (preset: Preset = 'balanced'): Promise<boolean> => N.requestStart(preset),
  stop: (): Promise<boolean> => N.stopStream(),
  isLive: (): Promise<boolean> => N.isLive(),
};
