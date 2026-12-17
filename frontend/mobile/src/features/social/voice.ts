import { useEffect, useRef } from 'react';
import {
  RecordingPresets,
  createAudioPlayer,
  requestRecordingPermissionsAsync,
  setAudioModeAsync,
  useAudioRecorder,
  type AudioPlayer,
} from 'expo-audio';
import { create } from 'zustand';

/**
 * Tin nhắn thoại (expo-audio):
 * - Phát: MỘT trình phát cho cả app, phát tin này thì tin đang phát dừng lại.
 * - Ghi: bọc recorder của expo-audio thành giao diện đơn giản để thay bằng bản giả khi test.
 */
type PlaybackState = { playingId: string | null; position: number; duration: number };
export const useVoicePlayback = create<PlaybackState>(() => ({ playingId: null, position: 0, duration: 0 }));

let player: AudioPlayer | null = null;
let unsubscribe: (() => void) | null = null;

export function stopVoice() {
  unsubscribe?.();
  unsubscribe = null;
  player?.remove();
  player = null;
  useVoicePlayback.setState({ playingId: null, position: 0, duration: 0 });
}

export async function playVoice(id: string, url: string) {
  const current = useVoicePlayback.getState().playingId;
  stopVoice();
  if (current === id) {
    return; // bấm lại tin đang phát = dừng
  }
  await setAudioModeAsync({ playsInSilentMode: true }).catch(() => undefined);
  const p = createAudioPlayer(url);
  player = p;
  const sub = p.addListener('playbackStatusUpdate', (status) => {
    if (status.didJustFinish) {
      stopVoice();
      return;
    }
    useVoicePlayback.setState({ position: status.currentTime ?? 0, duration: status.duration ?? 0 });
  });
  unsubscribe = () => sub.remove();
  useVoicePlayback.setState({ playingId: id, position: 0, duration: 0 });
  p.play();
}

/** Recorder tối giản (VoiceRecorderButton dùng; test thay bằng bản giả). */
export type VoiceRecorderLike = {
  start: () => Promise<boolean>;
  stop: () => Promise<string | null>;
  cancel: () => Promise<void>;
};

export function useExpoVoiceRecorder(): VoiceRecorderLike {
  const recorder = useAudioRecorder(RecordingPresets.HIGH_QUALITY);
  const ref = useRef(recorder);
  useEffect(() => {
    ref.current = recorder;
  });
  return {
    start: async () => {
      const permission = await requestRecordingPermissionsAsync();
      if (!permission.granted) {
        return false;
      }
      stopVoice();
      await setAudioModeAsync({ allowsRecording: true, playsInSilentMode: true });
      await ref.current.prepareToRecordAsync();
      ref.current.record();
      return true;
    },
    stop: async () => {
      await ref.current.stop();
      await setAudioModeAsync({ allowsRecording: false }).catch(() => undefined);
      return ref.current.uri ?? null;
    },
    cancel: async () => {
      await ref.current.stop().catch(() => undefined);
      await setAudioModeAsync({ allowsRecording: false }).catch(() => undefined);
    },
  };
}
