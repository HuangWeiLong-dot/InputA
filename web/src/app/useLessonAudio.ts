import { offline } from '../offline'
import { useCallback, useEffect, useRef, useState } from 'react'
import type { LingqClient } from '../api/client'
import type { TtsVoice } from '../api/types'
import { useI18n } from '../i18n/useI18n'

export interface MediaTrack {
  title: string
  artist?: string
  artwork?: string | null
}

const MEDIA_ACTIONS = ['play', 'pause', 'stop', 'seekbackward', 'seekforward', 'seekto'] as const

export function useLessonAudio(api: LingqClient, language: string | null) {
  const { t } = useI18n()
  const audioRef = useRef<HTMLAudioElement | null>(null)
  const voicesRef = useRef(new Map<string, TtsVoice[]>())
  const preferredVoiceRef = useRef(new Map<string, TtsVoice>())
  const [playing, setPlaying] = useState(false)
  const [duration, setDuration] = useState(0)
  const [position, setPosition] = useState(0)
  const [notice, setNotice] = useState<string | null>(null)

  const supportsMediaSession = typeof navigator !== 'undefined' && 'mediaSession' in navigator

  const setPlaybackState = useCallback((state: MediaSessionPlaybackState) => {
    if (!supportsMediaSession) return
    try {
      navigator.mediaSession.playbackState = state
    } catch {
      // 部分浏览器只读，忽略。
    }
  }, [supportsMediaSession])

  /** 系统进度条需要 duration/position 都合法，否则 setPositionState 会抛错。 */
  const syncPositionState = useCallback((audio: HTMLAudioElement) => {
    if (!supportsMediaSession) return
    if (!Number.isFinite(audio.duration) || audio.duration <= 0) return
    try {
      navigator.mediaSession.setPositionState({
        duration: audio.duration,
        playbackRate: audio.playbackRate || 1,
        position: Math.max(0, Math.min(audio.currentTime, audio.duration)),
      })
    } catch {
      // Safari 对参数更严格时直接跳过，不影响播放。
    }
  }, [supportsMediaSession])

  const stop = useCallback(() => {
    audioRef.current?.pause()
    audioRef.current = null
    setPlaying(false)
    setDuration(0)
    setPosition(0)
    setPlaybackState('none')
    if (supportsMediaSession) {
      try {
        navigator.mediaSession.metadata = null
      } catch {
        // 忽略。
      }
    }
  }, [setPlaybackState, supportsMediaSession])

  const setMetadata = useCallback((track: MediaTrack | undefined) => {
    if (!supportsMediaSession || !track || typeof MediaMetadata === 'undefined') return
    try {
      navigator.mediaSession.metadata = new MediaMetadata({
        title: track.title,
        artist: track.artist ?? 'InputA',
        album: language ?? '',
        artwork: track.artwork ? [{ src: track.artwork }] : [],
      })
    } catch {
      // 忽略不支持的字段。
    }
  }, [language, supportsMediaSession])

  const playUrl = useCallback((url: string, track?: MediaTrack) => {
    stop()
    const audio = new Audio(url)
    audio.preload = 'metadata'
    audio.onloadedmetadata = () => {
      setDuration(Number.isFinite(audio.duration) ? audio.duration : 0)
      syncPositionState(audio)
    }
    audio.ontimeupdate = () => {
      setPosition(audio.currentTime)
      syncPositionState(audio)
    }
    // 播放状态以媒体元素事件为准，系统控件和应用内按钮共用同一个来源。
    audio.onplay = () => {
      if (audioRef.current !== audio) return
      setPlaying(true)
      setPlaybackState('playing')
    }
    audio.onpause = () => {
      setPlaying(false)
      // stop() 会把 audioRef 置空并设为 none，延迟到达的 pause 不能覆盖它。
      if (audioRef.current === audio) setPlaybackState('paused')
    }
    audio.onended = () => {
      if (audioRef.current !== audio) return
      setPlaying(false)
      setPosition(0)
      setPlaybackState('none')
    }
    audio.onerror = () => {
      setPlaying(false)
      setPlaybackState('none')
      setNotice(t('audioError'))
    }
    setMetadata(track)
    audioRef.current = audio
    void audio.play().then(() => setPlaying(true)).catch(() => {
      setPlaybackState('paused')
      setNotice(t('audioError'))
    })
  }, [setMetadata, setPlaybackState, stop, syncPositionState, t])

  const toggle = useCallback((url: string | null, track?: MediaTrack) => {
    if (audioRef.current) {
      if (audioRef.current.paused) void audioRef.current.play().then(() => setPlaying(true)).catch(() => undefined)
      else audioRef.current.pause()
      return
    }
    if (url) playUrl(url, track)
    else setNotice(t('noAudio'))
  }, [playUrl, t])

  const seekTo = useCallback((time: number) => {
    const audio = audioRef.current
    if (!audio || !Number.isFinite(audio.duration)) return
    audio.currentTime = Math.max(0, Math.min(audio.duration, time))
    setPosition(audio.currentTime)
    syncPositionState(audio)
  }, [syncPositionState])

  const seek = useCallback((value: number) => {
    const audio = audioRef.current
    if (!audio || !Number.isFinite(audio.duration)) return
    seekTo(Math.max(0, Math.min(1, value)) * audio.duration)
  }, [seekTo])

  // 系统媒体键 / 蓝牙 / 浏览器媒体面板：全部转交给同一套播放控制。
  useEffect(() => {
    if (!supportsMediaSession) return
    const session = navigator.mediaSession
    const skip = (offset: number) => {
      const audio = audioRef.current
      if (!audio) return
      seekTo(audio.currentTime + offset)
    }
    try {
      session.setActionHandler('play', () => { void audioRef.current?.play().catch(() => undefined) })
      session.setActionHandler('pause', () => audioRef.current?.pause())
      session.setActionHandler('stop', () => stop())
      session.setActionHandler('seekbackward', (details) => skip(-(details.seekOffset ?? 10)))
      session.setActionHandler('seekforward', (details) => skip(details.seekOffset ?? 10))
      session.setActionHandler('seekto', (details) => {
        if (details.seekTime !== undefined) seekTo(details.seekTime)
      })
    } catch {
      // 不支持某些 action 的浏览器直接跳过。
    }
    return () => {
      for (const action of MEDIA_ACTIONS) {
        try {
          session.setActionHandler(action, null)
        } catch {
          // 忽略。
        }
      }
    }
  }, [seekTo, stop, supportsMediaSession])

  const pronounce = useCallback(async (text: string) => {
    if (!language || !text.trim()) return
    if(offline){
      const voice=window.speechSynthesis?.getVoices().find(v=>v.localService && v.lang.toLowerCase().split(/[-_]/)[0]===language)
      if(!voice){setNotice('Install an offline voice for this language to hear pronunciation.');return}
      speechSynthesis.cancel()
      const phrase=new SpeechSynthesisUtterance(text)
      phrase.voice=voice
      phrase.lang=voice.lang
      speechSynthesis.speak(phrase)
      return
    }
    let voices = voicesRef.current.get(language)
    if (!voices) {
      voices = await api.getTtsVoices(language)
      voicesRef.current.set(language, voices)
    }
    const preferred = preferredVoiceRef.current.get(language)
    const options = [...new Map([preferred, ...voices]
      .filter((voice): voice is TtsVoice => voice !== undefined)
      .map((voice) => [`${voice.appName}:${voice.voice}`, voice])).values()].slice(0, 3)
    for (const voice of options.length > 0 ? options : [undefined]) {
      try {
        const url = await api.getTtsUrl(language, text, voice)
        const audio = new Audio(url)
        await audio.play()
        if (voice) preferredVoiceRef.current.set(language, voice)
        return
      } catch {
        // 服务端音色都失败后再回退系统发音，避免点词没有反馈。
      }
    }
    if ('speechSynthesis' in window) {
      window.speechSynthesis.cancel()
      const utterance = new SpeechSynthesisUtterance(text)
      utterance.lang = language
      window.speechSynthesis.speak(utterance)
    }
  }, [api, language])

  useEffect(() => () => {
    audioRef.current?.pause()
    window.speechSynthesis?.cancel()
    if ('mediaSession' in navigator) {
      try {
        navigator.mediaSession.metadata = null
        navigator.mediaSession.playbackState = 'none'
      } catch {
        // 忽略。
      }
    }
  }, [])

  return { playing, duration, position, notice, toggle, seek, pronounce, stop, clearNotice: () => setNotice(null) }
}

export function formatTime(seconds: number) {
  if (!Number.isFinite(seconds) || seconds < 0) return '0:00'
  return `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, '0')}`
}
