export interface User {
  id: number
  username: string
  displayName: string
  bio: string | null
  avatarUrl: string | null
  createdAt: string
  followers: number
  following: number
  followedByMe: boolean
}

export interface Author {
  id: number
  username: string
  displayName: string
  avatarUrl: string | null
}

export interface Post {
  id: number
  author: Author
  text: string
  mediaUrls: string[]
  likeCount: number
  commentCount: number
  likedByMe: boolean
  createdAt: string
}

export interface Comment {
  id: number
  postId: number
  author: Author
  text: string
  createdAt: string
}

export interface Notification {
  id: number
  type: 'FOLLOW' | 'LIKE' | 'COMMENT'
  actor: Author
  postId: number | null
  preview: string | null
  read: boolean
  createdAt: string
}

export interface Message {
  id: number
  conversationId: number
  senderId: number
  /** Present on live (WebSocket) messages */
  sender: Author | null
  text: string
  createdAt: string
}

export interface Conversation {
  id: number
  other: Author
  lastMessage: Message | null
  unread: number
  /** The other person has read every message up to this id ("Seen") */
  otherLastReadMessageId: number
}

export interface ReadReceipt {
  conversationId: number
  userId: number
  lastReadMessageId: number
}

export interface Page<T> {
  items: T[]
  nextCursor: string | null
}

export interface AuthResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: User
}
