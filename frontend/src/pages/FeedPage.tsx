import { Link } from 'react-router'
import { Composer } from '../components/Composer'
import { PageHeader } from '../components/Layout'
import { PagedList } from '../components/PagedList'
import { PostCard } from '../components/PostCard'
import type { Post } from '../lib/types'

export function FeedPage() {
  return (
    <>
      <PageHeader title="Home" />
      <Composer />
      <PagedList<Post>
        queryKey={['posts', 'feed']}
        path="/feed"
        render={(post) => <PostCard post={post} />}
        empty={
          <>
            Your feed is empty. <Link to="/search" className="text-sky-600 hover:underline">Find people to follow</Link> or write your first post.
          </>
        }
      />
    </>
  )
}
